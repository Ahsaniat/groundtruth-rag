package dev.softwarefarm.groundtruth.retrieval;

import dev.softwarefarm.groundtruth.model.Models.RawChunk;
import dev.softwarefarm.groundtruth.model.Models.RetrievedChunk;
import dev.softwarefarm.groundtruth.util.Text;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Reciprocal Rank Fusion (RRF) of lexical and dense result lists, then a transparent rerank:
 * query-term coverage in the chunk and in its heading. No hidden model, so results are explainable.
 */
@Component
public class HybridRanker {

    public List<RetrievedChunk> fuseAndRerank(String question, List<RawChunk> vectorHits,
                                              List<RawChunk> lexicalHits, int rrfK, int topK) {
        Map<UUID, Mutable> byId = new LinkedHashMap<>();
        for (int i = 0; i < vectorHits.size(); i++) {
            RawChunk raw = vectorHits.get(i);
            Mutable m = byId.computeIfAbsent(raw.id(), id -> new Mutable(raw));
            m.vectorScore = raw.score();
            m.vectorRank = i + 1;
        }
        for (int i = 0; i < lexicalHits.size(); i++) {
            RawChunk raw = lexicalHits.get(i);
            Mutable m = byId.computeIfAbsent(raw.id(), id -> new Mutable(raw));
            m.lexicalScore = raw.score();
            m.lexicalRank = i + 1;
        }

        Set<String> queryTokens = new LinkedHashSet<>(Text.tokens(question));
        List<RetrievedChunk> ranked = new ArrayList<>(byId.size());
        for (Mutable m : byId.values()) {
            double fused = 0;
            if (m.vectorRank > 0) fused += 1.0 / (rrfK + m.vectorRank);
            if (m.lexicalRank > 0) fused += 1.0 / (rrfK + m.lexicalRank);
            double coverage = Text.coverage(queryTokens, m.raw.heading() + " " + m.raw.content());
            double headingCoverage = Text.coverage(queryTokens, m.raw.heading());
            double rerank = fused + 0.30 * coverage + 0.08 * headingCoverage;
            m.fused = fused;
            m.rerank = rerank;
            ranked.add(m.toResult());
        }

        ranked.sort(Comparator.comparingDouble(RetrievedChunk::rerankScore).reversed()
                .thenComparing(Comparator.comparingDouble(RetrievedChunk::fusedScore).reversed())
                .thenComparing(c -> c.chunkId().toString()));
        return ranked.size() <= topK ? ranked : new ArrayList<>(ranked.subList(0, topK));
    }

    public static int candidateCount(List<RawChunk> vectorHits, List<RawChunk> lexicalHits) {
        Set<UUID> ids = new LinkedHashSet<>();
        vectorHits.forEach(h -> ids.add(h.id()));
        lexicalHits.forEach(h -> ids.add(h.id()));
        return ids.size();
    }

    private static final class Mutable {
        final RawChunk raw;
        double vectorScore;
        double lexicalScore;
        int vectorRank;
        int lexicalRank;
        double fused;
        double rerank;

        Mutable(RawChunk raw) {
            this.raw = raw;
        }

        RetrievedChunk toResult() {
            return new RetrievedChunk(raw.id(), raw.documentId(), raw.docSlug(), raw.docTitle(),
                    raw.ordinal(), raw.heading(), raw.content(), vectorScore, lexicalScore,
                    vectorRank, lexicalRank, fused, rerank);
        }
    }
}
