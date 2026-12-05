package dev.softwarefarm.groundtruth.eval;

import tools.jackson.databind.ObjectMapper;
import dev.softwarefarm.groundtruth.answer.AnswerService;
import dev.softwarefarm.groundtruth.config.AppProperties;
import dev.softwarefarm.groundtruth.db.EvalRunRepository;
import dev.softwarefarm.groundtruth.model.Models.*;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class EvalService {
    private static final Logger log = LoggerFactory.getLogger(EvalService.class);
    private static final DateTimeFormatter STAMP = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final AnswerService answers;
    private final AppProperties properties;
    private final EvalRunRepository runs;
    private final ObjectMapper mapper;
    private final Counter evalRuns;

    public EvalService(AnswerService answers, AppProperties properties, EvalRunRepository runs,
                       ObjectMapper mapper, MeterRegistry meters) {
        this.answers = answers;
        this.properties = properties;
        this.runs = runs;
        this.mapper = mapper;
        this.evalRuns = meters.counter("groundtruth.eval.runs");
    }

    public EvalReport run(Integer requestedTopK) {
        List<GoldQuestion> gold = loadGold();
        int topK = requestedTopK == null ? properties.retrieval().topK()
                : Math.max(1, Math.min(requestedTopK, 20));
        List<QuestionResult> results = new ArrayList<>(gold.size());

        for (GoldQuestion q : gold) {
            AskResponse response = answers.ask(q.question(), topK);
            List<String> retrieved = distinctDocs(response.retrieval().chunks());
            List<String> cited = distinctCitations(response.citations());
            boolean retrievalHit = intersects(q.supportingDocs(), retrieved);
            boolean citationHit = intersects(q.supportingDocs(), cited);
            boolean termHit = q.expectedTerms() == null || q.expectedTerms().isEmpty()
                    || q.expectedTerms().stream().anyMatch(t -> containsTerm(response.answer(), t));
            results.add(new QuestionResult(q.id(), q.question(), retrievalHit, citationHit, termHit,
                    response.verifier().faithfulness(), retrieved, cited, response.latencyMs()));
        }

        EvalMetrics metrics = aggregate(results, topK);
        UUID runId = UUID.randomUUID();
        Instant generatedAt = Instant.now();
        String markdown = renderMarkdown(runId, generatedAt, metrics, results);
        EvalReport report = new EvalReport(runId, generatedAt, metrics, results, markdown);

        try {
            runs.insert(runId, topK, mapper.writeValueAsString(metrics), markdown);
            writeFiles(runId, report);
            evalRuns.increment();
        } catch (Exception e) {
            throw new IllegalStateException("Could not persist evaluation run: " + e.getMessage(), e);
        }
        log.info("evaluation finished questions={} recall={} citationRecall={} faithfulness={} ms={}",
                metrics.questions(), metrics.retrievalRecall(), metrics.citationRecall(),
                metrics.faithfulness(), metrics.meanLatencyMs());
        return report;
    }

    public List<EvalRunSummary> list() {
        List<EvalRunSummary> out = new ArrayList<>();
        for (EvalRunRepository.StoredEvalRun run : runs.list(20)) {
            try {
                EvalMetrics metrics = mapper.readValue(run.metricsJson(), EvalMetrics.class);
                out.add(new EvalRunSummary(run.id(), run.createdAt(), run.topK(), metrics));
            } catch (Exception e) {
                log.warn("skipping unreadable eval run {}: {}", run.id(), e.getMessage());
            }
        }
        return out;
    }

    public Optional<EvalRun> find(UUID id) {
        return runs.find(id).map(run -> {
            try {
                EvalMetrics metrics = mapper.readValue(run.metricsJson(), EvalMetrics.class);
                return new EvalRun(run.id(), run.createdAt(), run.topK(), metrics, run.reportMd());
            } catch (Exception e) {
                throw new IllegalStateException("Unreadable eval run " + id, e);
            }
        });
    }

    private EvalMetrics aggregate(List<QuestionResult> results, int topK) {
        int n = results.size();
        if (n == 0) return new EvalMetrics(0, topK, 0, 0, 0, 0, 0);
        double recall = results.stream().filter(QuestionResult::retrievalHit).count() / (double) n;
        double citationRecall = results.stream().filter(QuestionResult::citationHit).count() / (double) n;
        double faithfulness = results.stream().mapToDouble(QuestionResult::faithfulness).average().orElse(0);
        double termHit = results.stream().filter(QuestionResult::termHit).count() / (double) n;
        double latency = results.stream().mapToLong(QuestionResult::latencyMs).average().orElse(0);
        return new EvalMetrics(n, topK, round(recall), round(citationRecall), round(faithfulness),
                round(termHit), round(latency));
    }

    private List<GoldQuestion> loadGold() {
        Path file = Path.of(properties.corpusDir(), "gold-questions.jsonl");
        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("Gold questions not found: " + file.toAbsolutePath());
        }
        try {
            List<GoldQuestion> out = new ArrayList<>();
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.stripLeading().startsWith("//")) continue;
                out.add(mapper.readValue(line, GoldQuestion.class));
            }
            if (out.isEmpty()) throw new IllegalStateException("Gold questions file is empty: " + file);
            return out;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read gold questions: " + e.getMessage(), e);
        }
    }

    private void writeFiles(UUID runId, EvalReport report) throws IOException {
        Path dir = Path.of(properties.reportsDir());
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("eval-" + runId + ".md"), report.markdown(), StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("eval-" + runId + ".json"),
                mapper.writerWithDefaultPrettyPrinter().writeValueAsString(report), StandardCharsets.UTF_8);
    }

    private String renderMarkdown(UUID runId, Instant when, EvalMetrics m, List<QuestionResult> results) {
        StringBuilder md = new StringBuilder();
        md.append("# GroundTruth evaluation report\n\n");
        md.append("- Run: `").append(runId).append("`\n");
        md.append("- Generated: ").append(STAMP.format(when)).append("\n");
        md.append("- Retrieval top-k: ").append(m.topK()).append("\n");
        md.append("- Questions: ").append(m.questions()).append("\n\n");
        md.append("## Summary\n\n");
        md.append("| Metric | Value | Definition |\n|---|---:|---|\n");
        md.append("| Retrieval recall@k | ").append(pct(m.retrievalRecall()))
                .append(" | share of questions with a supporting document in the top-k chunks |\n");
        md.append("| Citation recall | ").append(pct(m.citationRecall()))
                .append(" | share of questions whose answer cites a supporting document |\n");
        md.append("| Faithfulness | ").append(pct(m.faithfulness()))
                .append(" | share of answer sentences supported by their cited chunk |\n");
        md.append("| Expected-term hit | ").append(pct(m.termHitRate()))
                .append(" | share of answers containing at least one gold expected term |\n");
        md.append("| Mean ask latency | ").append(fmt(m.meanLatencyMs())).append(" ms")
                .append(" | end-to-end retrieval + answer + verify |\n\n");

        md.append("## Per question\n\n");
        md.append("| # | Question | Retrieval hit | Citation hit | Faithfulness | Retrieved docs |\n");
        md.append("|---:|---|:---:|:---:|---:|---|\n");
        int i = 1;
        for (QuestionResult r : results) {
            md.append("| ").append(i++).append(" | ").append(escape(r.question()))
                    .append(" | ").append(r.retrievalHit() ? "yes" : "no")
                    .append(" | ").append(r.citationHit() ? "yes" : "no")
                    .append(" | ").append(pct(r.faithfulness()))
                    .append(" | ").append(String.join(", ", r.retrievedDocs()))
                    .append(" |\n");
        }
        md.append("\n## Reading this report\n\n");
        md.append("- Retrieval recall is **document-level**: a hit means any chunk from a gold supporting ")
                .append("document appears in the top-k, not that a specific sentence was retrieved.\n");
        md.append("- Faithfulness is measured by the same lexical verifier the API exposes. It catches ")
                .append("unsupported or uncited sentences, but it is not an NLI model.\n");
        md.append("- The default answerer is extractive, so faithfulness is high by construction; the ")
                .append("metric becomes meaningful when `ANSWER_MODE=llm` is enabled.\n");
        md.append("- Gold questions were written against the seeded corpus; this is a regression harness, ")
                .append("not a public benchmark.\n");
        return md.toString();
    }

    private static List<String> distinctDocs(List<RetrievedChunk> chunks) {
        LinkedHashSet<String> docs = new LinkedHashSet<>();
        chunks.forEach(c -> docs.add(c.docSlug()));
        return new ArrayList<>(docs);
    }

    private static List<String> distinctCitations(List<Citation> citations) {
        LinkedHashSet<String> docs = new LinkedHashSet<>();
        citations.forEach(c -> docs.add(c.docSlug()));
        return new ArrayList<>(docs);
    }

    private static boolean containsTerm(String answer, String term) {
        List<String> termTokens = dev.softwarefarm.groundtruth.util.Text.tokens(term);
        if (termTokens.isEmpty()) {
            return answer.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT));
        }
        var answerTokens = dev.softwarefarm.groundtruth.util.Text.tokenSet(answer);
        for (String token : termTokens) {
            if (!dev.softwarefarm.groundtruth.util.Text.containsToken(answerTokens, token)) return false;
        }
        return true;
    }

    private static boolean intersects(List<String> expected, List<String> actual) {
        if (expected == null || expected.isEmpty()) return false;
        for (String e : expected) if (actual.contains(e)) return true;
        return false;
    }

    private static String pct(double v) {
        return String.format(Locale.ROOT, "%.1f%%", v * 100);
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static String escape(String s) {
        return s.replace("|", "\\|");
    }

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
