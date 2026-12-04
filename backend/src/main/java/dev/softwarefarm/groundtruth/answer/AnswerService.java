package dev.softwarefarm.groundtruth.answer;

import dev.softwarefarm.groundtruth.config.AppProperties;
import dev.softwarefarm.groundtruth.model.Models.*;
import dev.softwarefarm.groundtruth.retrieval.RetrievalService;
import dev.softwarefarm.groundtruth.util.Text;
import dev.softwarefarm.groundtruth.verify.CitationVerifier;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class AnswerService {
    private static final Logger log = LoggerFactory.getLogger(AnswerService.class);

    private final RetrievalService retrieval;
    private final ExtractiveAnswerer extractive;
    private final LlmAnswerer llm;
    private final CitationVerifier verifier;
    private final AppProperties properties;
    private final Timer latency;
    private final Counter requests;

    public AnswerService(RetrievalService retrieval, ExtractiveAnswerer extractive, LlmAnswerer llm,
                         CitationVerifier verifier, AppProperties properties, MeterRegistry meters) {
        this.retrieval = retrieval;
        this.extractive = extractive;
        this.llm = llm;
        this.verifier = verifier;
        this.properties = properties;
        this.latency = meters.timer("groundtruth.ask.latency");
        this.requests = meters.counter("groundtruth.ask.requests");
    }

    public AskResponse ask(String question, Integer requestedTopK) {
        requests.increment();
        long start = System.nanoTime();
        RetrievalSummary retrievalSummary = retrieval.retrieve(question, requestedTopK);

        AnswerDraft draft = chooseDraft(question, retrievalSummary.chunks());
        Map<UUID, String> evidence = new LinkedHashMap<>();
        retrievalSummary.chunks().forEach(c -> evidence.put(c.chunkId(), c.content()));
        VerifierReport report = verifier.verify(draft.sentences(), evidence);

        Map<UUID, RetrievedChunk> byId = new LinkedHashMap<>();
        retrievalSummary.chunks().forEach(c -> byId.put(c.chunkId(), c));
        Map<String, Citation> citations = new LinkedHashMap<>();
        for (AnswerSentence sentence : draft.sentences()) {
            for (UUID id : sentence.citationIds()) {
                RetrievedChunk chunk = byId.get(id);
                if (chunk == null) continue;
                citations.putIfAbsent(id.toString(), new Citation(id.toString(), chunk.docSlug(),
                        chunk.docTitle(), chunk.heading(), round(chunk.rerankScore()),
                        Text.truncate(chunk.content(), 320)));
            }
        }

        long latencyMs = Duration.ofNanos(System.nanoTime() - start).toMillis();
        latency.record(latencyMs, TimeUnit.MILLISECONDS);
        log.info("answered question=\"{}\" strategy={} candidates={} citations={} faithfulness={} ms={}",
                Text.truncate(question, 120), draft.strategy(), retrievalSummary.candidates(),
                citations.size(), report.faithfulness(), latencyMs);

        return new AskResponse(question, draft.answer(), new ArrayList<>(citations.values()),
                report, retrievalSummary, latencyMs);
    }

    private AnswerDraft chooseDraft(String question, List<RetrievedChunk> chunks) {
        boolean wantsLlm = "llm".equalsIgnoreCase(properties.answer().mode());
        if (wantsLlm && properties.llm().configured()) {
            try {
                return llm.answer(question, chunks);
            } catch (RuntimeException e) {
                log.warn("LLM answer failed, falling back to extractive: {}", e.getMessage());
            }
        }
        return extractive.answer(question, chunks, properties.answer().maxSentences());
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
