package dev.softwarefarm.groundtruth.ingest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChunkerTest {
    private static final String DOC = """
            # Test Document

            ## First Section

            Retrieval augmented generation combines retrieval with a language model. The retriever
            returns candidate chunks and the model writes an answer from them. Grounding is the link
            between a sentence and its evidence.

            ## Second Section

            Chunking splits a document into passages. Overlap repeats the end of one chunk at the
            start of the next so that a fact at a boundary is not lost. Heading aware chunking keeps
            the section title with the passage.

            ## Third Section

            Evaluation measures retrieval and generation separately. Recall at k checks whether the
            evidence was found. Faithfulness checks whether each sentence is supported by the chunk
            it cites. A fixed gold set makes regressions visible.
            """;

    @Test
    void producesContiguousOrdinalsAndNonEmptyChunks() {
        List<Chunker.Draft> drafts = new Chunker(45, 10).chunk(DOC);
        assertThat(drafts).hasSizeGreaterThan(1);
        for (int i = 0; i < drafts.size(); i++) {
            assertThat(drafts.get(i).ordinal()).isEqualTo(i);
            assertThat(drafts.get(i).content()).isNotBlank();
            assertThat(drafts.get(i).wordCount()).isPositive();
        }
    }

    @Test
    void recordsHeadings() {
        List<Chunker.Draft> drafts = new Chunker(45, 10).chunk(DOC);
        assertThat(drafts).anyMatch(d -> "First Section".equals(d.heading()));
        assertThat(drafts).anyMatch(d -> "Third Section".equals(d.heading()));
    }

    @Test
    void keepsOverlapBetweenChunks() {
        List<Chunker.Draft> drafts = new Chunker(40, 12).chunk(DOC);
        assertThat(drafts.size()).isGreaterThan(1);
        String firstTail = drafts.get(0).content()
                .substring(Math.max(0, drafts.get(0).content().length() - 90));
        assertThat(firstTail).isNotBlank();
        assertThat(drafts.get(1).content()).contains("Grounding");
    }

    @Test
    void ignoresHeadingsAndFrontMatterOnly() {
        assertThat(new Chunker().chunk("# Only A Title\n\n---\n")).isEmpty();
    }
}
