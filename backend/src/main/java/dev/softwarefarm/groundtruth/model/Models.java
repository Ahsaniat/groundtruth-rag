package dev.softwarefarm.groundtruth.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** All API-facing records in one file, so the data contract is easy to review. */
public final class Models {
    private Models() {}

    public record DocumentRecord(UUID id, String slug, String title, String sourcePath,
                                 String contentHash, String license, Instant updatedAt) {}

    public record DocumentStatus(String slug, String title, String sourcePath, String contentHash,
                                 Instant updatedAt, long chunkCount) {}

    public record ChunkRecord(UUID id, UUID documentId, String docSlug, String docTitle,
                              int ordinal, String heading, String content, int wordCount,
                              float[] embedding) {}

    public record RawChunk(UUID id, UUID documentId, String docSlug, String docTitle,
                           int ordinal, String heading, String content, double score) {}

    public record RetrievedChunk(UUID chunkId, UUID documentId, String docSlug, String docTitle,
                                 int ordinal, String heading, String content,
                                 double vectorScore, double lexicalScore,
                                 int vectorRank, int lexicalRank,
                                 double fusedScore, double rerankScore) {}

    public record IngestStats(int documentsScanned, int inserted, int updated, int skipped,
                              int chunksWritten, long durationMs, String embeddingModel) {}

    public record IngestRun(long id, Instant startedAt, Instant finishedAt, String statsJson) {}

    public record IngestStatus(long documentCount, long chunkCount, List<DocumentStatus> documents,
                               IngestRun lastRun) {}

    public record AnswerSentence(String text, List<UUID> citationIds) {}

    public record Citation(String chunkId, String docSlug, String docTitle, String heading,
                           double score, String snippet) {}

    public record SentenceCheck(String sentence, boolean supported, double support,
                                List<String> citationIds, String note) {}

    public record VerifierReport(boolean allSupported, double faithfulness, int unsupportedCount,
                                 List<SentenceCheck> sentences) {}

    public record RetrievalSummary(int candidates, int topK, List<RetrievedChunk> chunks) {}

    public record AskResponse(String question, String answer, List<Citation> citations,
                              VerifierReport verifier, RetrievalSummary retrieval, long latencyMs) {}

    public record GoldQuestion(String id, String question, List<String> supportingDocs,
                               List<String> expectedTerms) {}

    public record QuestionResult(String id, String question, boolean retrievalHit, boolean citationHit,
                                 boolean termHit, double faithfulness, List<String> retrievedDocs,
                                 List<String> citedDocs, long latencyMs) {}

    public record EvalMetrics(int questions, int topK, double retrievalRecall, double citationRecall,
                              double faithfulness, double termHitRate, double meanLatencyMs) {}

    public record EvalReport(UUID runId, Instant generatedAt, EvalMetrics metrics,
                             List<QuestionResult> questions, String markdown) {}

    public record EvalRunSummary(UUID id, Instant createdAt, int topK, EvalMetrics metrics) {}

    public record EvalRun(UUID id, Instant createdAt, int topK, EvalMetrics metrics, String reportMd) {}
}
