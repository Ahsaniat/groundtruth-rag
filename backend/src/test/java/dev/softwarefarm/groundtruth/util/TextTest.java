package dev.softwarefarm.groundtruth.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextTest {
    @Test
    void tokensLowercaseAndDropStopwords() {
        assertThat(Text.tokens("The QUICK brown fox is in the garden"))
                .containsExactly("quick", "brown", "fox", "garden");
    }

    @Test
    void sentencesSplitOnTerminators() {
        List<String> sentences = Text.sentences("One thing happened. Then another did! Finally it ended.");
        assertThat(sentences).hasSize(3);
    }

    @Test
    void coverageCountsDistinctQueryTerms() {
        assertThat(Text.coverage(Text.tokenSet("postgres index"), "Postgres uses a GIN index"))
                .isEqualTo(1.0);
        assertThat(Text.coverage(Text.tokenSet("oracle index"), "Postgres uses a GIN index"))
                .isEqualTo(0.5);
    }

    @Test
    void wordCountIgnoresWhitespaceRuns() {
        assertThat(Text.wordCount("  one   two three ")).isEqualTo(3);
    }
}
