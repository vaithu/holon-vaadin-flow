package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.iyensoft.loadtest.controlplane.domain.EvidencePhase;
import com.iyensoft.loadtest.controlplane.domain.MetricDefinition;
import com.iyensoft.loadtest.controlplane.domain.RunEvidence;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;

import tools.jackson.databind.JsonNode;

/** Normalised run metrics and before/after evidence. */
@Repository
public class ResultStore {

	private static final RowMapper<RunMetric> METRIC = (rs, n) -> new RunMetric(rs.getString("metric_key"),
			rs.getString("scope"), rs.getString("stat"), rs.getDouble("value"));

	private static final RowMapper<MetricDefinition> DEFINITION = (rs, n) -> new MetricDefinition(
			rs.getString("metric_key"), rs.getString("source"), rs.getString("kind"), rs.getString("unit"),
			rs.getBoolean("higher_is_better"), rs.getString("description"));

	private final JdbcClient jdbc;
	private final Rows rows;
	private final RowMapper<RunEvidence> evidence;

	public ResultStore(JdbcClient jdbc, Rows rows) {
		this.jdbc = jdbc;
		this.rows = rows;
		this.evidence = (rs, n) -> new RunEvidence(EvidencePhase.of(rs.getString("phase")),
				instant(rs, "captured_at"), rows.json(rs, "payload"));
	}

	public List<MetricDefinition> findDefinitions() {
		return jdbc.sql("SELECT * FROM metric_definition ORDER BY metric_key").query(DEFINITION).list();
	}

	public Set<String> metricKeys() {
		return Set.copyOf(jdbc.sql("SELECT metric_key FROM metric_definition").query(String.class).list());
	}

	public void upsertMetrics(UUID runId, List<RunMetric> metrics) {
		for (RunMetric m : metrics) {
			jdbc.sql("""
					INSERT INTO run_metric (test_run_id, metric_key, scope, stat, value)
					VALUES (:r, :key, :scope, :stat, :value)
					ON CONFLICT (test_run_id, metric_key, scope, stat) DO UPDATE SET value = EXCLUDED.value""")
					.param("r", runId).param("key", m.metricKey()).param("scope", m.scope()).param("stat", m.stat())
					.param("value", m.value()).update();
		}
	}

	public void upsertPartial(UUID runId, String scope, JsonNode payload) {
		jdbc.sql("""
				INSERT INTO run_metric_partial (test_run_id, scope, payload) VALUES (:r, :scope, CAST(:payload AS jsonb))
				ON CONFLICT (test_run_id, scope) DO UPDATE SET payload = EXCLUDED.payload, received_at = now()""")
				.param("r", runId).param("scope", scope).param("payload", rows.text(payload)).update();
	}

	public List<JsonNode> findPartials(UUID runId) {
		return jdbc.sql("SELECT payload FROM run_metric_partial WHERE test_run_id = :r ORDER BY scope")
				.param("r", runId).query((rs, n) -> rows.json(rs, "payload")).list();
	}

	public List<RunMetric> findMetrics(UUID runId) {
		return jdbc.sql("SELECT * FROM run_metric WHERE test_run_id = :r ORDER BY metric_key, scope, stat")
				.param("r", runId).query(METRIC).list();
	}

	public RunEvidence upsertEvidence(UUID runId, EvidencePhase phase, JsonNode payload) {
		return jdbc.sql("""
				INSERT INTO run_evidence (test_run_id, phase, payload) VALUES (:r, :phase, CAST(:payload AS jsonb))
				ON CONFLICT (test_run_id, phase) DO UPDATE SET payload = EXCLUDED.payload, captured_at = now()
				RETURNING *""")
				.param("r", runId).param("phase", phase.value()).param("payload", rows.text(payload))
				.query(evidence).single();
	}

	public List<RunEvidence> findEvidence(UUID runId) {
		return jdbc.sql("SELECT * FROM run_evidence WHERE test_run_id = :r ORDER BY phase DESC")
				.param("r", runId).query(evidence).list();
	}
}
