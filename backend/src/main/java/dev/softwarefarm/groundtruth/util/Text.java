package dev.softwarefarm.groundtruth.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Small, dependency-free text helpers used by chunking, reranking, answering and verification. */
public final class Text {
    private Text() {}

    private static final Pattern SPLIT = Pattern.compile("[^a-z0-9]+");
    private static final Pattern SENTENCE_BREAK =
            Pattern.compile("(?<=[.!?])\\s+(?=[A-Z0-9\"'(*\\[])");

    public static final Set<String> STOPWORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "been", "but", "by", "can", "could",
            "did", "do", "does", "for", "from", "had", "has", "have", "how", "i", "if", "in",
            "into", "is", "it", "its", "may", "might", "must", "my", "no", "not", "of", "on",
            "or", "our", "should", "so", "than", "that", "the", "their", "then", "there",
            "these", "they", "this", "those", "to", "too", "under", "up", "us", "was", "we",
            "were", "what", "when", "where", "which", "while", "who", "why", "will", "with",
            "would", "you", "your");

    public static List<String> tokens(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String raw : SPLIT.split(text.toLowerCase(Locale.ROOT))) {
            if (raw.length() < 2 || STOPWORDS.contains(raw)) continue;
            out.add(raw);
        }
        return out;
    }

    public static Set<String> tokenSet(String text) {
        return new LinkedHashSet<>(tokens(text));
    }

    public static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) return out;
        for (String s : SENTENCE_BREAK.split(text.replace('\n', ' '))) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    /** Prefix/substring match absorbs simple English inflection: compute/computes, index/indexes. */
    public static boolean tokenMatches(String query, String token) {
        if (query.equals(token)) return true;
        if (query.length() >= 4 && token.length() >= 4) {
            if (token.startsWith(query) || query.startsWith(token)) return true;
            if (query.length() >= 5 && token.contains(query)) return true;
            int min = Math.min(query.length(), token.length());
            int common = 0;
            while (common < min && query.charAt(common) == token.charAt(common)) common++;
            if (common >= 4 && Math.abs(query.length() - token.length()) <= 3) return true;
        }
        return false;
    }

    public static boolean containsToken(Set<String> tokens, String query) {
        for (String token : tokens) if (tokenMatches(query, token)) return true;
        return false;
    }

    /** Inverse-document-frequency weights over the candidate pool, so rare query terms dominate. */
    public static java.util.Map<String, Double> idfWeights(Set<String> query, List<Set<String>> documents) {
        java.util.Map<String, Double> weights = new java.util.LinkedHashMap<>();
        for (String q : query) {
            int df = 0;
            for (Set<String> doc : documents) if (containsToken(doc, q)) df++;
            double weight = 1.0 + Math.log((documents.size() + 1.0) / (df + 1.0));
            weights.put(q, weight);
        }
        return weights;
    }

    public static double weightedCoverage(Set<String> query, java.util.Map<String, Double> weights, String text) {
        if (query.isEmpty()) return 0;
        Set<String> doc = tokenSet(text);
        double total = 0;
        double hit = 0;
        for (String q : query) {
            double weight = weights.getOrDefault(q, 1.0);
            total += weight;
            if (containsToken(doc, q)) hit += weight;
        }
        return total == 0 ? 0 : hit / total;
    }

    public static double coverage(Set<String> query, String text) {
        if (query.isEmpty()) return 0;
        Set<String> doc = tokenSet(text);
        int hit = 0;
        for (String q : query) if (doc.contains(q)) hit++;
        return (double) hit / query.size();
    }

    public static int wordCount(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }

    public static String truncate(String text, int max) {
        if (text == null) return "";
        String t = text.strip();
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }

    public static boolean containsNumber(String text) {
        return text.matches(".*\\d.*");
    }
}
