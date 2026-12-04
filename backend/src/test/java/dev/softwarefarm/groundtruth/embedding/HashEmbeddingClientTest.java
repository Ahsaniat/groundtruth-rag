package dev.softwarefarm.groundtruth.embedding;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HashEmbeddingClientTest {
    private final HashEmbeddingClient embedder = new HashEmbeddingClient(256);

    @Test
    void isDeterministic() {
        assertThat(embedder.embed("pgvector cosine index"))
                .containsExactly(embedder.embed("pgvector cosine index"));
    }

    @Test
    void isUnitLength() {
        float[] v = embedder.embed("retrieval augmented generation with citations");
        double norm = 0;
        for (float x : v) norm += (double) x * x;
        assertThat(Math.sqrt(norm)).isCloseTo(1.0, within(1e-5));
    }

    @Test
    void relatedTextScoresHigherThanUnrelated() {
        float[] query = embedder.embed("pgvector cosine distance index");
        float[] related = embedder.embed("pgvector uses a cosine distance operator for the index");
        float[] unrelated = embedder.embed("docker compose starts a postgres container");
        assertThat(cosine(query, related)).isGreaterThan(cosine(query, unrelated));
    }

    @Test
    void handlesEmptyInput() {
        float[] v = embedder.embed("the and of");
        assertThat(v).hasSize(256);
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0;
        for (int i = 0; i < a.length; i++) dot += a[i] * b[i];
        return dot;
    }
}
