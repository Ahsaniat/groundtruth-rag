package dev.softwarefarm.groundtruth.embedding;

import dev.softwarefarm.groundtruth.util.Text;

import java.util.List;

/**
 * Deterministic, dependency-free embedding used for offline runs, tests and CI.
 * It hashes unigrams and bigrams into a fixed-width vector. This is not a neural model;
 * it is a lexical embedder that keeps the whole stack free and reproducible.
 */
public class HashEmbeddingClient implements EmbeddingClient {
    private final int dimension;

    public HashEmbeddingClient(int dimension) {
        if (dimension < 8) throw new IllegalArgumentException("dimension must be >= 8");
        this.dimension = dimension;
    }

    @Override
    public String model() {
        return "local-hash-" + dimension;
    }

    @Override
    public int dimension() {
        return dimension;
    }

    @Override
    public float[] embed(String text) {
        float[] v = new float[dimension];
        List<String> tokens = Text.tokens(text);
        for (int i = 0; i < tokens.size(); i++) {
            add(v, tokens.get(i), 1.0f);
            if (i + 1 < tokens.size()) add(v, tokens.get(i) + "_" + tokens.get(i + 1), 0.5f);
        }
        normalize(v);
        return v;
    }

    private void add(float[] v, String feature, float weight) {
        int h = feature.hashCode();
        int idx = Math.floorMod(h, dimension);
        float sign = ((h >>> 31) & 1) == 0 ? 1f : -1f;
        v[idx] += sign * weight;
    }

    private static void normalize(float[] v) {
        double sum = 0;
        for (float x : v) sum += (double) x * x;
        double norm = Math.sqrt(sum);
        if (norm < 1e-9) {
            v[0] = 1f;
            return;
        }
        for (int i = 0; i < v.length; i++) v[i] = (float) (v[i] / norm);
    }
}
