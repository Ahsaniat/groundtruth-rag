package dev.softwarefarm.groundtruth.ingest;

import dev.softwarefarm.groundtruth.db.DocumentRepository;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Readiness for the queryable corpus. Liveness is the process itself, not this.
 *
 * <p>Details are deliberately narrow: a document count and a fixed reason, never a filesystem
 * path or a raw exception message.</p>
 */
@Component("corpus")
public class CorpusHealthIndicator implements HealthIndicator {
    private final DocumentRepository documents;
    private final IngestService ingest;

    public CorpusHealthIndicator(DocumentRepository documents, IngestService ingest) {
        this.documents = documents;
        this.ingest = ingest;
    }

    @Override
    public Health health() {
        long documentCount;
        try {
            documentCount = documents.documentCount();
        } catch (RuntimeException e) {
            return Health.down()
                    .withDetail("reason", "database unavailable")
                    .build();
        }
        if (documentCount == 0) {
            return Health.down()
                    .withDetail("reason", "corpus has no documents")
                    .withDetail("documents", documentCount)
                    .build();
        }
        if (ingest.lastIngestError() != null) {
            return Health.down()
                    .withDetail("reason", "last ingest failed")
                    .withDetail("documents", documentCount)
                    .build();
        }
        return Health.up()
                .withDetail("documents", documentCount)
                .build();
    }
}
