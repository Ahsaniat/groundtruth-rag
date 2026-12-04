package dev.softwarefarm.groundtruth.db;

import dev.softwarefarm.groundtruth.model.Models.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class DocumentRepository {
    private final JdbcTemplate jdbc;

    public DocumentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<DocumentRecord> DOC = (rs, i) -> new DocumentRecord(
            rs.getObject("id", java.util.UUID.class),
            rs.getString("slug"),
            rs.getString("title"),
            rs.getString("source_path"),
            rs.getString("content_hash"),
            rs.getString("license"),
            instant(rs, "updated_at"));

    public Optional<DocumentRecord> findBySlug(String slug) {
        List<DocumentRecord> rows = jdbc.query(
                "SELECT id, slug, title, source_path, content_hash, license, updated_at " +
                        "FROM documents WHERE slug = ?", DOC, slug);
        return rows.stream().findFirst();
    }

    public void upsert(DocumentRecord doc) {
        jdbc.update("""
                INSERT INTO documents (id, slug, title, source_path, content_hash, license)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (slug) DO UPDATE SET
                    title = EXCLUDED.title,
                    source_path = EXCLUDED.source_path,
                    content_hash = EXCLUDED.content_hash,
                    updated_at = now()
                """, doc.id(), doc.slug(), doc.title(), doc.sourcePath(), doc.contentHash(), doc.license());
    }

    public List<DocumentStatus> status() {
        return jdbc.query("""
                SELECT d.slug, d.title, d.source_path, d.content_hash, d.updated_at,
                       count(c.id) AS chunk_count
                FROM documents d
                LEFT JOIN chunks c ON c.document_id = d.id
                GROUP BY d.id
                ORDER BY d.slug
                """, (rs, i) -> new DocumentStatus(
                rs.getString("slug"),
                rs.getString("title"),
                rs.getString("source_path"),
                rs.getString("content_hash"),
                instant(rs, "updated_at"),
                rs.getLong("chunk_count")));
    }

    public long documentCount() {
        Long n = jdbc.queryForObject("SELECT count(*) FROM documents", Long.class);
        return n == null ? 0 : n;
    }

    public long chunkCount() {
        Long n = jdbc.queryForObject("SELECT count(*) FROM chunks", Long.class);
        return n == null ? 0 : n;
    }

    public void insertIngestRun(Instant startedAt, Instant finishedAt, String statsJson) {
        jdbc.update("INSERT INTO ingest_runs (started_at, finished_at, stats) VALUES (?, ?, CAST(? AS jsonb))",
                java.sql.Timestamp.from(startedAt), java.sql.Timestamp.from(finishedAt), statsJson);
    }

    public Optional<IngestRun> latestIngestRun() {
        List<IngestRun> runs = jdbc.query(
                "SELECT id, started_at, finished_at, stats::text AS stats FROM ingest_runs ORDER BY id DESC LIMIT 1",
                (rs, i) -> new IngestRun(rs.getLong("id"), instant(rs, "started_at"),
                        instant(rs, "finished_at"), rs.getString("stats")));
        return runs.stream().findFirst();
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        var ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }
}
