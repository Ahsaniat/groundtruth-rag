package dev.softwarefarm.groundtruth.ingest;

import dev.softwarefarm.groundtruth.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Optional self-seeding so `docker compose up` produces a queryable stack. */
@Component
public class StartupIngestRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(StartupIngestRunner.class);

    private final AppProperties properties;
    private final IngestService ingest;

    public StartupIngestRunner(AppProperties properties, IngestService ingest) {
        this.properties = properties;
        this.ingest = ingest;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.ingestOnStartup()) return;
        try {
            ingest.ingest();
        } catch (RuntimeException e) {
            log.error("startup ingest failed: {}", e.getMessage(), e);
        }
    }
}
