package dev.softwarefarm.groundtruth.ingest;

import dev.softwarefarm.groundtruth.config.AppProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Optional self-seeding so `docker compose up` produces a queryable stack. */
@Component
public class StartupIngestRunner implements ApplicationRunner {
    private final AppProperties properties;
    private final IngestService ingest;

    public StartupIngestRunner(AppProperties properties, IngestService ingest) {
        this.properties = properties;
        this.ingest = ingest;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.ingestOnStartup()) return;
        // Let the failure stop startup. A green container with an empty corpus is worse than a crash.
        ingest.ingest();
    }
}
