package dev.softwarefarm.groundtruth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "groundtruth")
public record AppProperties(
        String corpusDir,
        String reportsDir,
        boolean ingestOnStartup,
        Embedding embedding,
        Retrieval retrieval,
        Answer answer,
        Llm llm) {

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
