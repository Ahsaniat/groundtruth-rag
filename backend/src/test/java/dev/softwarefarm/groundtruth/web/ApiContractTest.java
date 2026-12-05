package dev.softwarefarm.groundtruth.web;

import dev.softwarefarm.groundtruth.answer.AnswerService;
import dev.softwarefarm.groundtruth.config.AppProperties;
import dev.softwarefarm.groundtruth.db.ChunkRepository;
import dev.softwarefarm.groundtruth.db.DocumentRepository;
import dev.softwarefarm.groundtruth.embedding.EmbeddingClient;
import dev.softwarefarm.groundtruth.eval.EvalService;
import dev.softwarefarm.groundtruth.ingest.IngestService;
import dev.softwarefarm.groundtruth.model.Models.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ApiControllers.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ApiContractTest.TestConfig.class)
class ApiContractTest {

    private static final UUID RUN_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID CHUNK_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Autowired MockMvc mockMvc;

    @MockitoBean IngestService ingest;
    @MockitoBean AnswerService answers;
    @MockitoBean EvalService eval;
    @MockitoBean EmbeddingClient embeddings;
    @MockitoBean DocumentRepository documents;
    @MockitoBean ChunkRepository chunks;

    private AskResponse askResponse;
    private EvalReport evalReport;

    @TestConfiguration
    static class TestConfig {
        @Bean
        AppProperties appProperties() {
            return new AppProperties(
                    "../corpus",
                    "target/test-reports",
                    false,
                    new AppProperties.Cors(List.of(
                            "http://localhost:3000", "http://localhost:5173")),
                    new AppProperties.Embedding("hash", "", "", "local-hash-384", 384, 30),
                    new AppProperties.Retrieval(6, 30, 30, 60),
                    new AppProperties.Answer("extractive", 2),
                    new AppProperties.Llm("", "", "", 60));
        }
    }

    @BeforeEach
    void setUp() {
        when(embeddings.model()).thenReturn("local-hash-384");
        when(documents.documentCount()).thenReturn(10L);
        when(chunks.count()).thenReturn(24);

        RetrievedChunk chunk = new RetrievedChunk(CHUNK_ID, UUID.randomUUID(),
                "vector-databases-pgvector", "Vector Search with pgvector", 0, "HNSW",
                "The HNSW index builds a multi-layer graph.", 0.9, 0.8, 1, 1, 0.03, 0.3);
        Citation citation = new Citation(CHUNK_ID.toString(), "vector-databases-pgvector",
                "Vector Search with pgvector", "HNSW", 0.3,
                "The HNSW index builds a multi-layer graph.");
        VerifierReport verifier = new VerifierReport(true, 1.0, 0,
                List.of(new SentenceCheck("The HNSW index builds a multi-layer graph.", true, 1.0,
                        List.of(CHUNK_ID.toString()), "supported by cited chunk")));
        askResponse = new AskResponse("Which index?", "The HNSW index builds a multi-layer graph.",
                List.of(citation), verifier, new RetrievalSummary(24, 6, List.of(chunk)), 12);

        EvalMetrics metrics = new EvalMetrics(20, 6, 1.0, 0.95, 1.0, 0.9, 15.0);
        evalReport = new EvalReport(RUN_ID, Instant.now(), metrics, List.of(),
                "# GroundTruth evaluation report\n\n- Retrieval top-k: 6\n");

        when(answers.ask(anyString(), any())).thenReturn(askResponse);
        when(ingest.ingest()).thenReturn(new IngestStats(10, 10, 0, 0, 24, 12, "local-hash-384"));
        when(ingest.status()).thenReturn(new IngestStatus(10, 24, List.of(), null));
        when(eval.run(any())).thenReturn(evalReport);
        when(eval.list()).thenReturn(List.of(new EvalRunSummary(RUN_ID, Instant.now(), 6,
                metrics)));
        when(eval.find(any())).thenReturn(Optional.of(new EvalRun(RUN_ID, Instant.now(), 6,
                metrics, evalReport.markdown())));
    }

    @Test
    void metaReturnsCounts() throws Exception {
        mockMvc.perform(get("/api/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("groundtruth"))
                .andExpect(jsonPath("$.documentCount").value(10))
                .andExpect(jsonPath("$.chunkCount").value(24));
    }

    @Test
    void ingestReturnsStats() throws Exception {
        mockMvc.perform(post("/api/ingest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentsScanned").value(10))
                .andExpect(jsonPath("$.chunksWritten").value(24));
    }

    @Test
    void ingestStatusReturnsDocumentList() throws Exception {
        mockMvc.perform(get("/api/ingest/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentCount").value(10))
                .andExpect(jsonPath("$.lastRun").doesNotExist());
    }

    @Test
    void askHappyPathReturnsCitations() throws Exception {
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Which index?\",\"topK\":6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(askResponse.answer()))
                .andExpect(jsonPath("$.citations[0].chunkId").value(CHUNK_ID.toString()))
                .andExpect(jsonPath("$.verifier.allSupported").value(true));
    }

    @Test
    void askAccepts3000CharacterQuestionAndTopK20() throws Exception {
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + "a".repeat(3000) + "\",\"topK\":20}"))
                .andExpect(status().isOk());
    }

    @Test
    void askRejectsEmptyQuestion() throws Exception {
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"\",\"topK\":6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void askRejects3001CharacterQuestion() throws Exception {
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + "a".repeat(3001) + "\",\"topK\":6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void askRejectsTopKZero() throws Exception {
        expectAskBadTopK(0);
    }

    @Test
    void askRejectsTopKTwentyOne() throws Exception {
        expectAskBadTopK(21);
    }

    @Test
    void askRejectsTopKOneThousand() throws Exception {
        expectAskBadTopK(1000);
    }

    private void expectAskBadTopK(int topK) throws Exception {
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Which index?\",\"topK\":" + topK + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void askRejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void evalRunHappyPathEchoesEffectiveTopK() throws Exception {
        mockMvc.perform(post("/api/eval/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topK\":6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.topK").value(6))
                .andExpect(jsonPath("$.metrics.questions").value(20));
    }

    @Test
    void evalRunWithoutBodyUsesDefault() throws Exception {
        when(eval.run(null)).thenReturn(evalReport);

        mockMvc.perform(post("/api/eval/run"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metrics.topK").value(6));
    }

    @Test
    void evalRejectsTopKZero() throws Exception {
        expectEvalBadTopK(0);
    }

    @Test
    void evalRejectsTopKTwentyOne() throws Exception {
        expectEvalBadTopK(21);
    }

    @Test
    void evalRejectsTopKOneThousand() throws Exception {
        expectEvalBadTopK(1000);
    }

    private void expectEvalBadTopK(int topK) throws Exception {
        mockMvc.perform(post("/api/eval/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topK\":" + topK + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void evalRunsListReturnsSummaries() throws Exception {
        mockMvc.perform(get("/api/eval/runs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(RUN_ID.toString()))
                .andExpect(jsonPath("$[0].topK").value(6));
    }

    @Test
    void evalRunReturnsStoredRun() throws Exception {
        mockMvc.perform(get("/api/eval/runs/" + RUN_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topK").value(6))
                .andExpect(jsonPath("$.reportMd").value(evalReport.markdown()));
    }

    @Test
    void evalRunRejectsInvalidUuid() throws Exception {
        mockMvc.perform(get("/api/eval/runs/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void evalRunMissingReturnsNotFound() throws Exception {
        when(eval.find(any())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/eval/runs/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void evalReportReturnsMarkdown() throws Exception {
        mockMvc.perform(get("/api/eval/runs/" + RUN_ID + "/report"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_MARKDOWN))
                .andExpect(content().string(evalReport.markdown()));
    }

    @Test
    void evalReportMissingReturnsNotFound() throws Exception {
        when(eval.find(any())).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/eval/runs/" + UUID.randomUUID() + "/report"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void unknownPathReturns404() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongMethodReturns405() throws Exception {
        mockMvc.perform(put("/api/meta"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error").value("method_not_allowed"));
    }

    @Test
    void corsFromEvilOriginIsRejected() throws Exception {
        mockMvc.perform(options("/api/ask")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void corsFromDashboardOriginIsAllowed() throws Exception {
        mockMvc.perform(options("/api/ask")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }
}
