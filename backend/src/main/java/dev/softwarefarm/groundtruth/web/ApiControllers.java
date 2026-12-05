package dev.softwarefarm.groundtruth.web;

import dev.softwarefarm.groundtruth.answer.AnswerService;
import dev.softwarefarm.groundtruth.config.AppProperties;
import dev.softwarefarm.groundtruth.db.ChunkRepository;
import dev.softwarefarm.groundtruth.db.DocumentRepository;
import dev.softwarefarm.groundtruth.embedding.EmbeddingClient;
import dev.softwarefarm.groundtruth.eval.EvalService;
import dev.softwarefarm.groundtruth.ingest.IngestService;
import dev.softwarefarm.groundtruth.model.Models.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ApiControllers {
    private final IngestService ingest;
    private final AnswerService answers;
    private final EvalService eval;
    private final AppProperties properties;
    private final EmbeddingClient embeddings;
    private final DocumentRepository documents;
    private final ChunkRepository chunks;

    public ApiControllers(IngestService ingest, AnswerService answers, EvalService eval,
                          AppProperties properties, EmbeddingClient embeddings,
                          DocumentRepository documents, ChunkRepository chunks) {
        this.ingest = ingest;
        this.answers = answers;
        this.eval = eval;
        this.properties = properties;
        this.embeddings = embeddings;
        this.documents = documents;
        this.chunks = chunks;
    }

    public record AskRequest(
            @NotBlank @Size(max = 3000) String question,
            @Min(1) @Max(20) Integer topK) {}

    public record EvalRequest(@Min(1) @Max(20) Integer topK) {}

    @PostMapping("/ingest")
    public IngestStats ingest() {
        return ingest.ingest();
    }

    @GetMapping("/ingest/status")
    public IngestStatus status() {
        return ingest.status();
    }

    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return answers.ask(request.question(), request.topK());
    }

    @PostMapping("/eval/run")
    public EvalReport runEval(@Valid @RequestBody(required = false) EvalRequest request) {
        return eval.run(request == null ? null : request.topK());
    }

    @GetMapping("/eval/runs")
    public List<EvalRunSummary> evalRuns() {
        return eval.list();
    }

    @GetMapping("/eval/runs/{id}")
    public EvalRun evalRun(@PathVariable UUID id) {
        return eval.find(id).orElseThrow(() -> new NotFound("No evaluation run " + id));
    }

    @GetMapping(value = "/eval/runs/{id}/report", produces = MediaType.TEXT_MARKDOWN_VALUE)
    public String evalReport(@PathVariable UUID id) {
        return eval.find(id).map(EvalRun::reportMd)
                .orElseThrow(() -> new NotFound("No evaluation run " + id));
    }

    @GetMapping("/meta")
    public Map<String, Object> meta() {
        AppProperties.Embedding e = properties.embedding();
        return Map.of(
                "service", "groundtruth",
                "embeddingModel", embeddings.model(),
                "embeddingMode", e.mode(),
                "embeddingDimension", e.dimension(),
                "answerMode", properties.answer().mode(),
                "llmConfigured", properties.llm().configured(),
                "topK", properties.retrieval().topK(),
                "documentCount", documents.documentCount(),
                "chunkCount", chunks.count());
    }

    public static class NotFound extends RuntimeException {
        public NotFound(String message) {
            super(message);
        }
    }
}
