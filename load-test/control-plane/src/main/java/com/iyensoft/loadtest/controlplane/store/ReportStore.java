package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;
import static com.iyensoft.loadtest.controlplane.store.Rows.uuid;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.JsonNode;

/** Generated run reports (stored inline) and recorded run comparisons. */
@Repository
public class ReportStore {

	public static final String INLINE = "db:inline";

	public record StoredReport(String format, String content, UUID baselineRunId, JsonNode options, String sha256,
			long sizeBytes, Instant createdAt) {
	}

	private final JdbcClient jdbc;
	private final Rows rows;

	public ReportStore(JdbcClient jdbc, Rows rows) {
		this.jdbc = jdbc;
		this.rows = rows;
	}

	public Optional<StoredReport> find(UUID runId, String format) {
		return jdbc.sql("""
				SELECT format, content, baseline_run_id, options, sha256, size_bytes, created_at
				FROM report WHERE test_run_id = :r AND format = :f AND content IS NOT NULL""")
				.param("r", runId).param("f", format)
				.query((rs, n) -> new StoredReport(rs.getString("format"), rs.getString("content"),
						uuid(rs, "baseline_run_id"), rows.json(rs, "options"), rs.getString("sha256"),
						rs.getLong("size_bytes"), instant(rs, "created_at")))
				.optional();
	}

	public void save(UUID runId, String format, String content, UUID baselineRunId, JsonNode options) {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		jdbc.sql("""
				INSERT INTO report (test_run_id, format, storage_uri, sha256, size_bytes, content, baseline_run_id, options)
				VALUES (:r, :f, :uri, :sha, :size, :content, :baseline, CAST(:options AS jsonb))
				ON CONFLICT (test_run_id, format) DO UPDATE SET storage_uri = EXCLUDED.storage_uri,
				    sha256 = EXCLUDED.sha256, size_bytes = EXCLUDED.size_bytes, content = EXCLUDED.content,
				    baseline_run_id = EXCLUDED.baseline_run_id, options = EXCLUDED.options, created_at = now()""")
				.param("r", runId).param("f", format).param("uri", INLINE).param("sha", sha256(bytes))
				.param("size", (long) bytes.length).param("content", content).param("baseline", baselineRunId)
				.param("options", rows.text(options)).update();
	}

	/** Drops stored reports of the run and of every run that used it as baseline; they are regenerated on demand. */
	public int invalidate(UUID runId) {
		return jdbc.sql("DELETE FROM report WHERE test_run_id = :r OR baseline_run_id = :r").param("r", runId)
				.update();
	}

	public void saveComparison(UUID baselineRunId, UUID candidateRunId, JsonNode result) {
		jdbc.sql("""
				INSERT INTO run_comparison (baseline_run_id, candidate_run_id, result)
				VALUES (:b, :c, CAST(:result AS jsonb))
				ON CONFLICT (baseline_run_id, candidate_run_id) DO UPDATE SET result = EXCLUDED.result, created_at = now()""")
				.param("b", baselineRunId).param("c", candidateRunId).param("result", rows.text(result)).update();
	}

	static String sha256(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
