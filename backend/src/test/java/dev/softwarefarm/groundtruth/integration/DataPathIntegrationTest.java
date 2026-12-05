package dev.softwarefarm.groundtruth.integration;

import dev.softwarefarm.groundtruth.answer.AnswerService;
import dev.softwarefarm.groundtruth.db.ChunkRepository;
import dev.softwarefarm.groundtruth.db.DocumentRepository;
import dev.softwarefarm.groundtruth.embedding.EmbeddingClient;
import dev.softwarefarm.groundtruth.eval.EvalService;
import dev.softwarefarm.groundtruth.ingest.IngestService;
import dev.softwarefarm.groundtruth.model.Models.AskResponse;
import dev.softwarefarm.groundtruth.model.Models.EvalReport;
import dev.softwarefarm.groundtruth.model.Models.EvalRun;
import dev.softwarefarm.groundtruth.model.Models.IngestStats;
import dev.softwarefarm.groundtruth.model.Models.RawChunk;
import dev.softwarefarm.groundtruth.model.Models.RetrievalSummary;
import dev.softwarefarm.groundtruth.retrieval.RetrievalService;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * L2 integration coverage against the real schema, Flyway and pgvector.
 *
 * <p>The tests are ordered because they describe one lifecycle: a clean database, the first
 * ingest, an idempotent second ingest, retrieval, ask and eval.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DataPathIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("pgvector/pgvector:pg16")
                    .withDatabaseName("groundtruth")
                    .withUsername("groundtruth")
                    .withPassword("groundtruth");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @Autowired IngestService ingest;
    @Autowired DocumentRepository documents;
    @Autowired ChunkRepository chunks;
    @Autowired RetrievalService retrieval;
    @Autowired AnswerService answers;
    @Autowired EvalService eval;
    @Autowired EmbeddingClient embeddings;

    @Test
    @Order(1)
    void cleanDatabaseStartsEmptyAfterFlyway() {
        assertThat(documents.documentCount()).isZero();
        assertThat(chunks.count()).isZero();
    }

    @Test
    @Order(2)
    void firstIngestLoadsSeedCorpus() {
        IngestStats stats = ingest.ingest();

        assertThat(stats.documentsScanned()).isEqualTo(10);
        assertThat(stats.inserted()).isEqualTo(10);
        assertThat(stats.chunksWritten()).isEqualTo(24);
        assertThat(documents.documentCount()).isEqualTo(10);
        assertThat(chunks.count()).isEqualTo(24);
    }

    @Test
    @Order(3)
    void secondIngestIsIdempotent() {
        IngestStats stats = ingest.ingest();

        assertThat(stats.documentsScanned()).isEqualTo(10);
        assertThat(stats.skipped()).isEqualTo(10);
        assertThat(stats.chunksWritten()).isZero();
        assertThat(documents.documentCount()).isEqualTo(10);
        assertThat(chunks.count()).isEqualTo(24);
    }

    @Test
    @Order(4)
    void lexicalAndVectorRetrievalReturnRankedChunks() {
        List<RawChunk> lexical = chunks.lexicalSearch("HNSW index", 5);
        assertThat(lexical).isNotEmpty();
        for (int i = 1; i < lexical.size(); i++) {
            assertThat(lexical.get(i - 1).score()).isGreaterThanOrEqualTo(lexical.get(i).score());
        }

        String vector = EmbeddingClient.toVectorLiteral(embeddings.embed("HNSW index"));
        List<RawChunk> dense = chunks.vectorSearch(vector, 5);
        assertThat(dense).isNotEmpty();
        for (int i = 1; i < dense.size(); i++) {
            assertThat(dense.get(i - 1).score()).isGreaterThanOrEqualTo(dense.get(i).score());
        }

        RetrievalSummary fused = retrieval.retrieve(
                "Which index does pgvector use for approximate nearest neighbour search?", 6);
        assertThat(fused.topK()).isEqualTo(6);
        assertThat(fused.chunks()).hasSize(6);
    }

    @Test
    @Order(5)
    void askReturnsVerifiedCitationsWithStableIds() {
        AskResponse first = answers.ask(
                "Which index does pgvector use for approximate nearest neighbour search?", 6);
        AskResponse second = answers.ask(
                "Which index does pgvector use for approximate nearest neighbour search?", 6);

        assertThat(first.answer()).containsIgnoringCase("HNSW");
        assertThat(first.citations()).isNotEmpty();
        assertThat(first.verifier().allSupported()).isTrue();

        List<UUID> retrievedIds = first.retrieval().chunks().stream()
                .map(chunk -> chunk.chunkId())
                .toList();
        assertThat(first.citations())
                .allSatisfy(citation -> assertThat(retrievedIds)
                        .contains(UUID.fromString(citation.chunkId())));

        assertThat(second.citations().getFirst().chunkId())
                .isEqualTo(first.citations().getFirst().chunkId());
    }

    @Test
    @Order(6)
    void evalRunPersistsMetricsAndEffectiveTopK() {
        EvalReport report = eval.run(6);

        assertThat(report.metrics().questions()).isEqualTo(20);
        assertThat(report.metrics().topK()).isEqualTo(6);
        assertThat(eval.list()).hasSize(1);

        EvalRun stored = eval.find(report.runId()).orElseThrow();
        assertThat(stored.topK()).isEqualTo(6);
        assertThat(stored.reportMd()).contains("Retrieval top-k: 6");
    }
}
