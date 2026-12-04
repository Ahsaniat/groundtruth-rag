package dev.softwarefarm.groundtruth.retrieval;

import dev.softwarefarm.groundtruth.config.AppProperties;
import dev.softwarefarm.groundtruth.db.ChunkRepository;
import dev.softwarefarm.groundtruth.embedding.EmbeddingClient;
import dev.softwarefarm.groundtruth.model.Models.RawChunk;
import dev.softwarefarm.groundtruth.model.Models.RetrievedChunk;
import dev.softwarefarm.groundtruth.model.Models.RetrievalSummary;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RetrievalService {
    private final ChunkRepository chunks;
    private final EmbeddingClient embeddings;
    private final HybridRanker ranker;
    private final AppProperties properties;

    public RetrievalService(ChunkRepository chunks, EmbeddingClient embeddings,
                            HybridRanker ranker, AppProperties properties) {
        this.chunks = chunks;
        this.embeddings = embeddings;
        this.ranker = ranker;
        this.properties = properties;
    }

    public RetrievalSummary retrieve(String question, Integer requestedTopK) {
        AppProperties.Retrieval cfg = properties.retrieval();
        int topK = requestedTopK == null ? cfg.topK() : Math.max(1, Math.min(requestedTopK, 20));

        float[] queryVector = embeddings.embed(question);
        String literal = EmbeddingClient.toVectorLiteral(queryVector);
        List<RawChunk> vectorHits = chunks.vectorSearch(literal, cfg.vectorK());
        List<RawChunk> lexicalHits = chunks.lexicalSearch(question, cfg.lexicalK());
        List<RetrievedChunk> fused = ranker.fuseAndRerank(question, vectorHits, lexicalHits,
                cfg.rrfK(), topK);
        int candidates = HybridRanker.candidateCount(vectorHits, lexicalHits);
        return new RetrievalSummary(candidates, topK, fused);
    }
}
