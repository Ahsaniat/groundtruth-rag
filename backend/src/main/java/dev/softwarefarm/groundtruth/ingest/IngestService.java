package dev.softwarefarm.groundtruth.ingest;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.softwarefarm.groundtruth.config.AppProperties;
import dev.softwarefarm.groundtruth.db.ChunkRepository;
import dev.softwarefarm.groundtruth.db.DocumentRepository;
import dev.softwarefarm.groundtruth.embedding.EmbeddingClient;
import dev.softwarefarm.groundtruth.ingest.Chunker.Draft;
import dev.softwarefarm.groundtruth.model.Models.*;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

@Service
public class IngestService {
    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    private final AppProperties properties;
    private final DocumentRepository documents;
    private final ChunkRepository chunks;
    private final EmbeddingClient embeddings;
    private final Chunker chunker;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper;
    private final Counter inserted;
    private final Counter updated;
    private final Counter skipped;
    private volatile String lastIngestError;

    public IngestService(AppProperties properties, DocumentRepository documents, ChunkRepository chunks,
                         EmbeddingClient embeddings, Chunker chunker, TransactionTemplate tx,
                         ObjectMapper mapper, MeterRegistry meters) {
        this.properties = properties;
        this.documents = documents;
        this.chunks = chunks;
        this.embeddings = embeddings;
        this.chunker = chunker;
        this.tx = tx;
        this.mapper = mapper;
        this.inserted = meters.counter("groundtruth.ingest.documents", "result", "inserted");
        this.updated = meters.counter("groundtruth.ingest.documents", "result", "updated");
        this.skipped = meters.counter("groundtruth.ingest.documents", "result", "skipped");
    }

    public synchronized IngestStats ingest() {
        try {
            IngestStats stats = runIngest();
            lastIngestError = null;
            return stats;
        } catch (RuntimeException e) {
            lastIngestError = e.getMessage();
            throw e;
        }
    }

    /** Null when the last completed ingest succeeded. */
    public String lastIngestError() {
        return lastIngestError;
    }

    private IngestStats runIngest() {
        Instant started = Instant.now();
        Path corpus = Path.of(properties.corpusDir());
        if (!Files.isDirectory(corpus)) {
            throw new IllegalStateException("Corpus directory not found: " + corpus.toAbsolutePath()
                    + " (set CORPUS_DIR)");
        }
        List<Path> files;
        try (Stream<Path> stream = Files.list(corpus)) {
            files = stream.filter(p -> p.getFileName().toString().endsWith(".md"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot list corpus " + corpus, e);
        }
        if (files.isEmpty()) {
            throw new IllegalStateException("Corpus directory has no .md files: " + corpus.toAbsolutePath());
        }

        int insertedCount = 0;
        int updatedCount = 0;
        int skippedCount = 0;
        int chunksWritten = 0;

        for (Path file : files) {
            String slug = slug(file);
            String markdown;
            try {
                markdown = Files.readString(file, StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + file, e);
            }
            String hash = sha256(markdown);
            String title = title(markdown, slug);
            Optional<DocumentRecord> existing = documents.findBySlug(slug);

            if (existing.isPresent() && existing.get().contentHash().equals(hash)) {
                skippedCount++;
                skipped.increment();
                continue;
            }

            UUID documentId = existing.map(DocumentRecord::id)
                    .orElseGet(() -> UUID.nameUUIDFromBytes(("doc:" + slug).getBytes(StandardCharsets.UTF_8)));
            List<Draft> drafts = chunker.chunk(markdown);
            List<float[]> vectors = embeddings.embedAll(
                    drafts.stream().map(d -> embeddingText(d, title)).toList());

            List<ChunkRecord> records = new ArrayList<>(drafts.size());
            for (int i = 0; i < drafts.size(); i++) {
                Draft d = drafts.get(i);
                UUID chunkId = UUID.nameUUIDFromBytes(
                        ("chunk:" + slug + ":" + d.ordinal()).getBytes(StandardCharsets.UTF_8));
                records.add(new ChunkRecord(chunkId, documentId, slug, title, d.ordinal(),
                        d.heading(), d.content(), d.wordCount(), vectors.get(i)));
            }

            DocumentRecord doc = new DocumentRecord(documentId, slug, title,
                    corpus.relativize(file).toString(), hash, "CC0-1.0", Instant.now());

            tx.executeWithoutResult(status -> {
                documents.upsert(doc);
                chunks.deleteByDocumentId(documentId);
                chunks.insertAll(records);
            });

            chunksWritten += records.size();
            if (existing.isPresent()) {
                updatedCount++;
                updated.increment();
            } else {
                insertedCount++;
                inserted.increment();
            }
            log.info("ingested document slug={} chunks={} words={}", slug, records.size(),
                    drafts.stream().mapToInt(Draft::wordCount).sum());
        }

        long durationMs = Duration.between(started, Instant.now()).toMillis();
        IngestStats stats = new IngestStats(files.size(), insertedCount, updatedCount, skippedCount,
                chunksWritten, durationMs, embeddings.model());
        try {
            documents.insertIngestRun(started, Instant.now(), mapper.writeValueAsString(stats));
        } catch (Exception e) {
            log.warn("could not persist ingest run: {}", e.getMessage());
        }
        log.info("ingest finished scanned={} inserted={} updated={} skipped={} chunks={} ms={}",
                stats.documentsScanned(), stats.inserted(), stats.updated(), stats.skipped(),
                stats.chunksWritten(), stats.durationMs());
        return stats;
    }

    public IngestStatus status() {
        return new IngestStatus(documents.documentCount(), documents.chunkCount(),
                documents.status(), documents.latestIngestRun().orElse(null));
    }

    private static String embeddingText(Draft draft, String title) {
        String heading = draft.heading() == null ? "" : draft.heading();
        return title + "\n" + heading + "\n" + draft.content();
    }

    private static String slug(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - 3);
    }

    private static String title(String markdown, String slug) {
        for (String line : markdown.split("\n")) {
            String t = line.strip();
            if (t.startsWith("# ")) return t.substring(2).strip();
        }
        return slug.replace('-', ' ');
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
