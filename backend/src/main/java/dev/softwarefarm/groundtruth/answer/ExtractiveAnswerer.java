package dev.softwarefarm.groundtruth.answer;

import dev.softwarefarm.groundtruth.model.Models.AnswerSentence;
import dev.softwarefarm.groundtruth.model.Models.RetrievedChunk;
import dev.softwarefarm.groundtruth.util.Text;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Free, deterministic baseline: compose the answer from the highest-scoring corpus sentences,
 * each sentence carrying the chunk it came from. Every claim is traceable by construction.
 *
 * <p>Sentence selection is deliberately conservative: it drops chunks far below the top result,
 * weights rare query terms by inverse document frequency, and keeps only sentences close to the
 * best sentence. A wide net produced fluent-looking but off-topic padding; precision matters more
 * than length for a grounded answer.
 */
@Component
public class ExtractiveAnswerer {

    private record Candidate(String sentence, UUID chunkId, int chunkIndex, double coverage, double score) {}

    private static final Pattern LITERAL = Pattern.compile("[<>=]{2,}");

    public AnswerDraft answer(String question, List<RetrievedChunk> chunks, int maxSentences) {
        if (chunks.isEmpty()) {
            return new AnswerDraft("No supporting passages were found in the indexed corpus.",
                    List.of(), "extractive");
        }
        Set<String> queryTokens = Text.tokenSet(question);
        String lowerQuestion = question.toLowerCase(Locale.ROOT);
        boolean numeric = lowerQuestion.matches(
                ".*(how many|how much|how long|number|size|dimension|percent|score|minimum|maximum).*");
        boolean definitional = lowerQuestion.matches(
                ".*(what is|what are|what does|how is|how are|define|definition|meaning).*");
        boolean formulaic = lowerQuestion.matches(".*(formula|equation|score equal|how does .* work).*");

        double topRank = chunks.get(0).rerankScore();
        double poolFloor = Math.max(0.02, topRank * 0.72);
        List<RetrievedChunk> pool = chunks.stream().filter(c -> c.rerankScore() >= poolFloor).toList();
        if (pool.isEmpty()) pool = List.of(chunks.get(0));

        List<Set<String>> chunkTokens = pool.stream().map(c -> Text.tokenSet(c.content())).toList();
        Map<String, Double> weights = Text.idfWeights(queryTokens, chunkTokens);

        List<Candidate> candidates = new ArrayList<>();
        for (int ci = 0; ci < pool.size(); ci++) {
            RetrievedChunk chunk = pool.get(ci);
            double chunkRank = topRank <= 0 ? 1.0 : Math.min(1.0, chunk.rerankScore() / topRank);
            double headingCoverage = Text.weightedCoverage(queryTokens, weights, chunk.heading());
            for (String sentence : Text.sentences(chunk.content())) {
                int words = Text.wordCount(sentence);
                if (words < 6) continue;
                double coverage = Text.weightedCoverage(queryTokens, weights, sentence);
                if (coverage < 0.18) continue;
                double lengthPrior = words >= 8 && words <= 32 ? 1.0 : 0.5;
                double score = 0.60 * coverage + 0.27 * chunkRank
                        + 0.08 * headingCoverage + 0.05 * lengthPrior;
                if (numeric && Text.containsNumber(sentence)) score += 0.15;
                if (definitional) {
                    String lower = sentence.toLowerCase(Locale.ROOT);
                    boolean defines = lower.matches(".*\\b(is|are|means|measure|measures|defined|refers to)\\b.*");
                    if (defines && startsWithQueryTerm(sentence, queryTokens)) score += 0.28;
                    else if (defines) score += 0.05;
                }
                if (formulaic && sentence.toLowerCase(Locale.ROOT).matches(
                        ".*\\b(sum|equal|divided|plus|multiplied)\\b.*")) score += 0.12;
                candidates.add(new Candidate(sentence.strip(), chunk.chunkId(), ci, coverage, score));
            }
        }
        // If the question names a literal such as <=>, only sentences containing it can answer it.
        List<String> literals = new ArrayList<>();
        Matcher literalMatcher = LITERAL.matcher(question);
        while (literalMatcher.find()) literals.add(literalMatcher.group());
        if (!literals.isEmpty()) {
            List<Candidate> literalHits = candidates.stream()
                    .filter(c -> literals.stream().anyMatch(c.sentence()::contains)).toList();
            if (!literalHits.isEmpty()) candidates = new ArrayList<>(literalHits);
        }
        if (candidates.isEmpty()) {
            String fallback = Text.sentences(pool.get(0).content()).stream()
                    .findFirst().orElse(pool.get(0).content());
            return new AnswerDraft(fallback,
                    List.of(new AnswerSentence(fallback, List.of(pool.get(0).chunkId()))), "extractive");
        }
        candidates.sort((a, b) -> Double.compare(b.score(), a.score()));

        double floor = Math.max(0.30, candidates.get(0).score() * 0.72);
        List<Candidate> viable = candidates.stream().filter(c -> c.score() >= floor).toList();
        if (viable.isEmpty()) viable = List.of(candidates.get(0));

        List<Candidate> selected = new ArrayList<>();
        List<String> selectedText = new ArrayList<>();
        Set<UUID> usedChunks = new HashSet<>();
        for (Candidate c : viable) {
            if (selected.size() >= maxSentences) break;
            if (usedChunks.contains(c.chunkId())) continue;
            if (isDuplicate(c.sentence(), selectedText)) continue;
            selected.add(c);
            selectedText.add(c.sentence());
            usedChunks.add(c.chunkId());
        }
        for (Candidate c : viable) {
            if (selected.size() >= maxSentences) break;
            if (selected.contains(c) || isDuplicate(c.sentence(), selectedText)) continue;
            selected.add(c);
            selectedText.add(c.sentence());
        }
        selected.sort((a, b) -> Integer.compare(a.chunkIndex(), b.chunkIndex()));

        List<AnswerSentence> sentences = selected.stream()
                .map(c -> new AnswerSentence(c.sentence(), List.of(c.chunkId())))
                .toList();
        String answer = String.join(" ", sentences.stream().map(AnswerSentence::text).toList());
        return new AnswerDraft(answer, sentences, "extractive");
    }

    private boolean startsWithQueryTerm(String sentence, Set<String> queryTokens) {
        List<String> first = Text.tokens(sentence);
        int limit = Math.min(3, first.size());
        for (int i = 0; i < limit; i++) {
            for (String q : queryTokens) if (Text.tokenMatches(q, first.get(i))) return true;
        }
        return false;
    }

    private boolean isDuplicate(String sentence, List<String> selected) {
        Set<String> tokens = Text.tokenSet(sentence);
        for (String other : selected) {
            Set<String> otherTokens = Text.tokenSet(other);
            if (otherTokens.isEmpty() || tokens.isEmpty()) continue;
            int inter = 0;
            for (String t : tokens) if (otherTokens.contains(t)) inter++;
            double jaccard = (double) inter / (tokens.size() + otherTokens.size() - inter);
            if (jaccard > 0.75) return true;
        }
        return false;
    }
}
