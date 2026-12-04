package dev.softwarefarm.groundtruth.embedding;

import dev.softwarefarm.groundtruth.config.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EmbeddingConfig {

    @Bean
    public EmbeddingClient embeddingClient(AppProperties properties) {
        AppProperties.Embedding cfg = properties.embedding();
        if ("http".equalsIgnoreCase(cfg.mode()) || "openai".equalsIgnoreCase(cfg.mode())) {
            return new HttpEmbeddingClient(cfg.baseUrl(), cfg.apiKey(), cfg.model(),
                    cfg.dimension(), cfg.timeoutSeconds());
        }
        return new HashEmbeddingClient(cfg.dimension());
    }
}
