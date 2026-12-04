package dev.softwarefarm.groundtruth.answer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.softwarefarm.groundtruth.config.AppProperties;
import dev.softwarefarm.groundtruth.model.Models.AnswerSentence;
import dev.softwarefarm.groundtruth.model.Models.RetrievedChunk;
import dev.softwarefarm.groundtruth.util.Text;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Optional grounded answerer for any OpenAI-compatible chat endpoint. Off unless configured. */
@Component
public class LlmAnswerer {
    private static final Pattern CITATION = Pattern.compile(
            "\\[([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})]");

    private final AppProperties properties;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    public LlmAnswerer(AppProperties properties) {
        this.properties = properties;
    }

    public AnswerDraft answer(String question, List<RetrievedChunk> chunks) {
        AppProperties.Llm cfg = properties.llm();
        try {
            String system = """
                    You answer strictly from the supplied evidence chunks. Write at most four sentences.
                    After every sentence, add the chunk id of the evidence you used in square brackets,
                    exactly like [<uuid>]. Never invent a chunk id. If the evidence does not contain the
                    answer, say: "The corpus does not support an answer." and cite nothing.
                    """;
            StringBuilder user = new StringBuilder("Question: ").append(question)
                    .append("\n\nEvidence chunks:\n");
            for (RetrievedChunk chunk : chunks) {
                user.append("\n--- chunk ").append(chunk.chunkId()).append(" | ")
                        .append(chunk.docTitle()).append(" | ").append(chunk.heading()).append("\n")
                        .append(chunk.content()).append("\n");
            }

            ObjectNode body = mapper.createObjectNode();
            body.put("model", cfg.model());
            body.put("temperature", 0);
            ArrayNode messages = body.putArray("messages");
            messages.addObject().put("role", "system").put("content", system);
            messages.addObject().put("role", "user").put("content", user.toString());

            HttpRequest.Builder request = HttpRequest.newBuilder(
                            URI.create(cfg.baseUrl().replaceAll("/+$", "") + "/chat/completions"))
                    .timeout(Duration.ofSeconds(cfg.timeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            if (cfg.apiKey() != null && !cfg.apiKey().isBlank()) {
                request.header("Authorization", "Bearer " + cfg.apiKey());
            }
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("LLM endpoint returned HTTP " + response.statusCode());
            }
            String content = mapper.readTree(response.body())
                    .path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) throw new IllegalStateException("LLM returned an empty answer");

            List<AnswerSentence> sentences = new ArrayList<>();
            for (String raw : Text.sentences(content)) {
                Matcher matcher = CITATION.matcher(raw);
                List<UUID> ids = new ArrayList<>();
                while (matcher.find()) ids.add(UUID.fromString(matcher.group(1)));
                String cleaned = raw.replaceAll("\\[[0-9a-fA-F-]{36}]", "")
                        .replaceAll("\\s+", " ").strip();
                if (!cleaned.isEmpty()) sentences.add(new AnswerSentence(cleaned, ids));
            }
            String answer = String.join(" ", sentences.stream().map(AnswerSentence::text).toList());
            return new AnswerDraft(answer, sentences, "llm:" + cfg.model());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("LLM call interrupted", e);
        } catch (Exception e) {
            if (e instanceof IllegalStateException ise) throw ise;
            throw new IllegalStateException("LLM call failed: " + e.getMessage(), e);
        }
    }
}
