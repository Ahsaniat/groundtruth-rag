package dev.softwarefarm.groundtruth.retrieval;

import dev.softwarefarm.groundtruth.model.Models.RawChunk;
import dev.softwarefarm.groundtruth.model.Models.RetrievedChunk;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class HybridRankerTest {
    private final HybridRanker ranker = new HybridRanker();

    private static RawChunk chunk(String slug, String text, double score) {
        UUID id = UUID.nameUUIDFromBytes(slug.getBytes());
        return new RawChunk(id, UUID.randomUUID(), slug, slug, 0, "Heading", text, score);
    }

    @Test
    void documentInBothListsOutranksDocumentInOne() {
        RawChunk a = chunk("a", "alpha retrieval", 0.9);
        RawChunk b = chunk("b", "beta retrieval evidence", 0.8);
        RawChunk c = chunk("c", "gamma", 0.1);

        List<RetrievedChunk> ranked = ranker.fuseAndRerank("retrieval evidence",
                List.of(a, b, c), List.of(b, c, a), 60, 3);

        assertThat(ranked.get(0).docSlug()).isEqualTo("b");
        assertThat(ranked).allMatch(r -> r.vectorRank() > 0);
    }

    @Test
    void respectsTopKLimit() {
        RawChunk a = chunk("a", "alpha", 0.9);
        RawChunk b = chunk("b", "beta", 0.8);
        List<RetrievedChunk> ranked = ranker.fuseAndRerank("alpha", List.of(a, b), List.of(), 60, 1);
        assertThat(ranked).hasSize(1);
        assertThat(ranked.get(0).docSlug()).isEqualTo("a");
    }

    @Test
    void recordsBothRawScoresAndRanks() {
        RawChunk a = chunk("a", "alpha", 0.9);
        List<RetrievedChunk> ranked = ranker.fuseAndRerank("alpha", List.of(a), List.of(a), 60, 1);
        RetrievedChunk hit = ranked.get(0);
        assertThat(hit.vectorScore()).isEqualTo(0.9);
        assertThat(hit.lexicalScore()).isEqualTo(0.9);
        assertThat(hit.vectorRank()).isEqualTo(1);
        assertThat(hit.lexicalRank()).isEqualTo(1);
        assertThat(hit.fusedScore()).isGreaterThan(0);
    }
}
