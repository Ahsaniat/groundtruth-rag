package dev.softwarefarm.groundtruth.verify;

import dev.softwarefarm.groundtruth.model.Models.AnswerSentence;
import dev.softwarefarm.groundtruth.model.Models.SentenceCheck;
import dev.softwarefarm.groundtruth.model.Models.VerifierReport;
import dev.softwarefarm.groundtruth.util.Text;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks every answer sentence against the chunk(s) it cites.
 * Support = share of the sentence's content words present in the cited evidence.
 * A number that does not appear in the evidence is treated as unsupported, even if the prose matches.
 * This is a lexical entailment proxy, deliberately transparent and cheap; it is not an NLI model.
 */
@Component
public class CitationVerifier {
    public static final double SUPPORT_THRESHOLD = 0.65;
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)*");

    public VerifierReport verify(List<AnswerSentence> sentences, Map<UUID, String> evidence) {
        if (sentences.isEmpty()) {
            return new VerifierReport(false, 0.0, 0, List.of());
        }
        List<SentenceCheck> checks = new ArrayList<>(sentences.size());
        int supported = 0;
        for (AnswerSentence sentence : sentences) {
            SentenceCheck check = check(sentence, evidence);
            checks.add(check);
            if (check.supported()) supported++;
        }
        double faithfulness = (double) supported / checks.size();
        VerifierReport report = new VerifierReport(
                supported == checks.size(), round(faithfulness), checks.size() - supported, checks);
        return report;
    }

    private SentenceCheck check(AnswerSentence sentence, Map<UUID, String> evidence) {
        List<String> ids = sentence.citationIds() == null ? List.of()
                : sentence.citationIds().stream().map(UUID::toString).toList();
        if (ids.isEmpty()) {
            return new SentenceCheck(sentence.text(), false, 0.0, ids, "no citation");
        }
        Set<String> sentenceTokens = Text.tokenSet(sentence.text());
        if (sentenceTokens.isEmpty()) {
            return new SentenceCheck(sentence.text(), false, 0.0, ids, "empty sentence");
        }

        double best = 0.0;
        boolean foundCitedChunk = false;
        boolean numbersPresent = true;
        List<String> missingNumbers = new ArrayList<>();
        for (UUID id : sentence.citationIds()) {
            String chunk = evidence.get(id);
            if (chunk == null) continue;
            foundCitedChunk = true;
            Set<String> chunkTokens = Text.tokenSet(chunk);
            int overlap = 0;
            for (String t : sentenceTokens) if (chunkTokens.contains(t)) overlap++;
            best = Math.max(best, (double) overlap / sentenceTokens.size());

            Matcher matcher = NUMBER.matcher(sentence.text());
            while (matcher.find()) {
                if (!chunk.contains(matcher.group())) {
                    numbersPresent = false;
                    missingNumbers.add(matcher.group());
                }
            }
        }

        if (!foundCitedChunk) {
            return new SentenceCheck(sentence.text(), false, 0.0, ids,
                    "cited chunk is not in the retrieved evidence");
        }
        double support = round(best);
        if (!numbersPresent) {
            return new SentenceCheck(sentence.text(), false, support, ids,
                    "number not present in cited chunk: " + String.join(", ", missingNumbers));
        }
        if (support < SUPPORT_THRESHOLD) {
            return new SentenceCheck(sentence.text(), false, support, ids, "weak support in cited chunk");
        }
        return new SentenceCheck(sentence.text(), true, support, ids, "supported by cited chunk");
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
