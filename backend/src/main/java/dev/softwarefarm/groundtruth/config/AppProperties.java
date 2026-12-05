package dev.softwarefarm.groundtruth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "groundtruth")
public record AppProperties(
        String corpusDir,
        String reportsDir,
        boolean ingestOnStartup,
        Cors cors,
        Embedding embedding,
        Retrieval retrieval,
        Answer answer,
        Llm llm) {

    public record Cors(List<String> allowedOrigins) {}

    public record Embedding(String mode, String baseUrl, String apiKey, String model,
                            int dimension, int timeoutSeconds) {}

    public record Retrieval(int topK, int vectorK, int lexicalK, int rrfK) {}

    public record Answer(String mode, int maxSentences) {}

    public record Llm(String baseUrl, String apiKey, String model, int timeoutSeconds) {
        public boolean configured() {
            return baseUrl != null && !baseUrl.isBlank()
                    && model != null && !model.isBlank();
        }
    }
}
