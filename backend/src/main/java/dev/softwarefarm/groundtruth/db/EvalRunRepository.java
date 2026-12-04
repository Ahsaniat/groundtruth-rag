package dev.softwarefarm.groundtruth.db;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class EvalRunRepository {
    private final JdbcTemplate jdbc;

    public EvalRunRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record StoredEvalRun(UUID id, Instant createdAt, int topK, String metricsJson, String reportMd) {}

    public void insert(UUID id, int topK, String metricsJson, String reportMd) {
        jdbc.update("INSERT INTO eval_runs (id, top_k, metrics, report_md) VALUES (?, ?, CAST(? AS jsonb), ?)",
                id, topK, metricsJson, reportMd);
    }

    public List<StoredEvalRun> list(int limit) {
        return jdbc.query("SELECT id, created_at, top_k, metrics::text AS metrics, report_md " +
                "FROM eval_runs ORDER BY created_at DESC LIMIT ?", this::map, limit);
    }

    public Optional<StoredEvalRun> find(UUID id) {
        return jdbc.query("SELECT id, created_at, top_k, metrics::text AS metrics, report_md " +
                "FROM eval_runs WHERE id = ?", this::map, id).stream().findFirst();
    }

    private StoredEvalRun map(ResultSet rs, int i) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        return new StoredEvalRun(
                rs.getObject("id", UUID.class),
                ts == null ? null : ts.toInstant(),
                rs.getInt("top_k"),
                rs.getString("metrics"),
                rs.getString("report_md"));
    }
}
