package dev.softwarefarm.groundtruth.db;

import dev.softwarefarm.groundtruth.embedding.EmbeddingClient;
import dev.softwarefarm.groundtruth.model.Models.ChunkRecord;
import dev.softwarefarm.groundtruth.model.Models.RawChunk;
import dev.softwarefarm.groundtruth.util.Text;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public class ChunkRepository {
    private final JdbcTemplate jdbc;

    public ChunkRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void deleteByDocumentId(UUID documentId) {
        jdbc.update("DELETE FROM chunks WHERE document_id = ?", documentId);
    }

    public void insertAll(List<ChunkRecord> chunks) {
        if (chunks.isEmpty()) return;
        jdbc.batchUpdate("""
                INSERT INTO chunks (id, document_id, ordinal, heading, content, word_count, embedding)
                VALUES (?, ?, ?, ?, ?, ?, CAST(? AS vector))
                """, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                ChunkRecord c = chunks.get(i);
                ps.setObject(1, c.id());
                ps.setObject(2, c.documentId());
                ps.setInt(3, c.ordinal());
                ps.setString(4, c.heading());
                ps.setString(5, c.content());
                ps.setInt(6, c.wordCount());
                ps.setString(7, EmbeddingClient.toVectorLiteral(c.embedding()));
            }

            @Override
            public int getBatchSize() {
                return chunks.size();
            }
        });
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM chunks", Integer.class);
        return n == null ? 0 : n;
    }

    public List<RawChunk> vectorSearch(String vectorLiteral, int limit) {
        return jdbc.query("""
                SELECT c.id, c.document_id, d.slug, d.title, c.ordinal, c.heading, c.content,
                       1 - (c.embedding <=> CAST(? AS vector)) AS score
                FROM chunks c
                JOIN documents d ON d.id = c.document_id
                ORDER BY c.embedding <=> CAST(? AS vector)
                LIMIT ?
                """, (rs, i) -> new RawChunk(
                rs.getObject("id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getString("slug"),
                rs.getString("title"),
                rs.getInt("ordinal"),
                rs.getString("heading"),
                rs.getString("content"),
                rs.getDouble("score")), vectorLiteral, vectorLiteral, limit);
    }

    public List<RawChunk> lexicalSearch(String query, int limit) {
        // websearch_to_tsquery ANDs space-separated terms, which matches almost nothing.
        // OR the terms and let ts_rank_cd order by how many (and how closely) they occur.
        List<String> terms = Text.tokens(query);
        if (terms.isEmpty()) return List.of();
        String orQuery = String.join(" OR ", terms);
        try {
            return jdbc.query("""
                    SELECT c.id, c.document_id, d.slug, d.title, c.ordinal, c.heading, c.content,
                           ts_rank_cd(c.tsv, websearch_to_tsquery('english', ?)) AS score
                    FROM chunks c
                    JOIN documents d ON d.id = c.document_id
                    WHERE c.tsv @@ websearch_to_tsquery('english', ?)
                    ORDER BY score DESC, c.ordinal ASC
                    LIMIT ?
                    """, (rs, i) -> new RawChunk(
                    rs.getObject("id", UUID.class),
                    rs.getObject("document_id", UUID.class),
                    rs.getString("slug"),
                    rs.getString("title"),
                    rs.getInt("ordinal"),
                    rs.getString("heading"),
                    rs.getString("content"),
                    rs.getDouble("score")), orQuery, orQuery, limit);
        } catch (RuntimeException e) {
            // A query made only of stopwords produces an empty tsquery; dense retrieval still runs.
            return List.of();
        }
    }

    public List<RawChunk> findByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        return jdbc.query("""
                SELECT c.id, c.document_id, d.slug, d.title, c.ordinal, c.heading, c.content, 0 AS score
                FROM chunks c JOIN documents d ON d.id = c.document_id
                WHERE c.id = ANY(?)
                """, (rs, i) -> new RawChunk(
                rs.getObject("id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getString("slug"),
                rs.getString("title"),
                rs.getInt("ordinal"),
                rs.getString("heading"),
                rs.getString("content"),
                0), (Object) ids.toArray(new UUID[0]));
    }
}
