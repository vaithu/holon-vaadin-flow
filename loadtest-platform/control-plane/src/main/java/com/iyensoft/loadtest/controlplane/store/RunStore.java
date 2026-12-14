package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;
import static com.iyensoft.loadtest.controlplane.store.Rows.uuid;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.iyensoft.loadtest.controlplane.domain.RunStatus;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.domain.RunWorker;
import com.iyensoft.loadtest.controlplane.domain.RunWorkerStatus;
import com.iyensoft.loadtest.controlplane.domain.TestRun;
import com.iyensoft.loadtest.controlplane.domain.WorkerKind;

import tools.jackson.databind.JsonNode;

/** Test runs, their scenario versions and worker assignments. */
@Repository
public class RunStore {

	private static final String SELECT_SUMMARY = """
			SELECT r.id, r.run_number, a.app_key, e.env_key, p.profile_key, r.label, r.status, r.status_reason,
			       coalesce((r.configuration #>> '{workload,peakVus}')::int, 0) AS peak_vus,
			       r.requested_by, r.created_at, r.started_at, r.finished_at
			FROM test_run r
			JOIN environment e ON e.id = r.environment_id
			JOIN application a ON a.id = e.application_id
			LEFT JOIN workload_profile p ON p.id = r.workload_profile_id""";

	private static final RowMapper<RunSummary> SUMMARY = (rs, n) -> new RunSummary(uuid(rs, "id"),
			rs.getLong("run_number"), rs.getString("app_key"), rs.getString("env_key"), rs.getString("profile_key"),
			rs.getString("label"), RunStatus.of(rs.getString("status")), rs.getString("status_reason"),
			rs.getInt("peak_vus"), rs.getString("requested_by"), instant(rs, "created_at"),
			instant(rs, "started_at"), instant(rs, "finished_at"));

	private final JdbcClient jdbc;
	private final Rows rows;
	private final RowMapper<TestRun> run;
	private final RowMapper<RunWorker> runWorker;

	public RunStore(JdbcClient jdbc, Rows rows) {
		this.jdbc = jdbc;
		this.rows = rows;
		this.run = (rs, n) -> new TestRun(uuid(rs, "id"), rs.getLong("run_number"), uuid(rs, "environment_id"),
				uuid(rs, "workload_profile_id"), rs.getString("label"), rows.json(rs, "configuration"),
				RunStatus.of(rs.getString("status")), rs.getString("status_reason"), rs.getString("requested_by"),
				instant(rs, "created_at"), instant(rs, "started_at"), instant(rs, "finished_at"),
				instant(rs, "start_at"));
		this.runWorker = (rs, n) -> new RunWorker(uuid(rs, "worker_id"), rs.getString("name"),
				WorkerKind.of(rs.getString("kind")), rs.getInt("assigned_vus"),
				RunWorkerStatus.of(rs.getString("status")), rows.json(rs, "health"), instant(rs, "started_at"),
				instant(rs, "finished_at"));
	}

	public TestRun insert(UUID environmentId, UUID profileId, String label, JsonNode configuration,
			String requestedBy) {
		return jdbc.sql("""
				INSERT INTO test_run (environment_id, workload_profile_id, label, configuration, requested_by)
				VALUES (:env, :profile, :label, CAST(:config AS jsonb), :by) RETURNING *""")
				.param("env", environmentId).param("profile", profileId).param("label", label)
				.param("config", rows.text(configuration)).param("by", requestedBy)
				.query(run).single();
	}

	public void addScenario(UUID runId, UUID scenarioVersionId, int weight) {
		jdbc.sql("INSERT INTO test_run_scenario (test_run_id, scenario_version_id, weight) VALUES (:r, :v, :w)")
				.param("r", runId).param("v", scenarioVersionId).param("w", weight).update();
	}

	public Optional<TestRun> findById(UUID id) {
		return jdbc.sql("SELECT * FROM test_run WHERE id = :id").param("id", id).query(run).optional();
	}

	public Optional<TestRun> findByNumber(long runNumber) {
		return jdbc.sql("SELECT * FROM test_run WHERE run_number = :n").param("n", runNumber).query(run).optional();
	}

	public Optional<TestRun> lock(UUID id) {
		return jdbc.sql("SELECT * FROM test_run WHERE id = :id FOR UPDATE").param("id", id).query(run).optional();
	}

	public Optional<RunSummary> findSummary(UUID id) {
		return jdbc.sql(SELECT_SUMMARY + " WHERE r.id = :id").param("id", id).query(SUMMARY).optional();
	}

	public List<RunSummary> search(String applicationKey, RunStatus status, int limit) {
		return jdbc.sql(SELECT_SUMMARY + """
				 WHERE (CAST(:app AS text) IS NULL OR a.app_key = :app)
				   AND (CAST(:status AS text) IS NULL OR r.status = :status)
				ORDER BY r.run_number DESC LIMIT :limit""")
				.param("app", applicationKey).param("status", status == null ? null : status.value())
				.param("limit", limit).query(SUMMARY).list();
	}

	/** Changes status only if the run is currently in one of {@code from}; returns false otherwise. */
	public boolean transition(UUID id, List<RunStatus> from, RunStatus to, String reason) {
		return jdbc.sql("""
				UPDATE test_run SET status = :to, status_reason = coalesce(:reason, status_reason),
				       started_at = CASE WHEN :to = 'running' THEN now() ELSE started_at END,
				       finished_at = CASE WHEN :terminal THEN now() ELSE finished_at END
				WHERE id = :id AND status IN (:from)""")
				.param("id", id).param("to", to.value()).param("reason", reason).param("terminal", to.terminal())
				.param("from", from.stream().map(RunStatus::value).toList())
				.update() == 1;
	}

	public void assignWorker(UUID runId, UUID workerId, int vus) {
		jdbc.sql("INSERT INTO test_run_worker (test_run_id, worker_id, assigned_vus) VALUES (:r, :w, :vus)")
				.param("r", runId).param("w", workerId).param("vus", vus).update();
	}

	public List<RunWorker> findWorkers(UUID runId) {
		return jdbc.sql("""
				SELECT rw.*, w.name, w.kind FROM test_run_worker rw JOIN worker w ON w.id = rw.worker_id
				WHERE rw.test_run_id = :r ORDER BY w.name""")
				.param("r", runId).query(runWorker).list();
	}

	public List<UUID> findWorkerIds(UUID runId) {
		return jdbc.sql("SELECT worker_id FROM test_run_worker WHERE test_run_id = :r").param("r", runId)
				.query(UUID.class).list();
	}

	public boolean updateWorker(UUID runId, UUID workerId, RunWorkerStatus status, JsonNode health) {
		return jdbc.sql("""
				UPDATE test_run_worker SET status = :status,
				       health = coalesce(CAST(:health AS jsonb), health),
				       started_at = CASE WHEN :status = 'running' AND started_at IS NULL THEN now() ELSE started_at END,
				       finished_at = CASE WHEN :status IN ('finished', 'failed') THEN now() ELSE finished_at END
				WHERE test_run_id = :r AND worker_id = :w""")
				.param("r", runId).param("w", workerId).param("status", status.value())
				.param("health", rows.text(health)).update() == 1;
	}

	/** Closes every still-active assignment of a run (used when the run ends). */
	public void finishActiveWorkers(UUID runId, RunWorkerStatus status) {
		jdbc.sql("""
				UPDATE test_run_worker SET status = :status, finished_at = now()
				WHERE test_run_id = :r AND status IN ('assigned', 'ready', 'running')""")
				.param("r", runId).param("status", status.value()).update();
	}

	/** Fails active assignments of the given workers on running runs; returns the affected run ids. */
	public List<UUID> failAssignmentsOf(List<UUID> workerIds) {
		if (workerIds.isEmpty()) {
			return List.of();
		}
		return jdbc.sql("""
				UPDATE test_run_worker rw SET status = 'failed', finished_at = now(),
				       health = rw.health || '{"reason":"heartbeat timeout"}'::jsonb
				FROM test_run r
				WHERE r.id = rw.test_run_id AND r.status = 'running'
				  AND rw.worker_id IN (:ids) AND rw.status IN ('assigned', 'ready', 'running')
				RETURNING rw.test_run_id""")
				.param("ids", workerIds).query(UUID.class).list();
	}

	/** Running runs this worker holds an active assignment for. */
	public List<TestRun> findAssignments(UUID workerId) {
		return jdbc.sql("""
				SELECT r.* FROM test_run r JOIN test_run_worker rw ON rw.test_run_id = r.id
				WHERE rw.worker_id = :w AND r.status = 'running' AND rw.status IN ('assigned', 'ready', 'running')
				ORDER BY r.run_number""")
				.param("w", workerId).query(run).list();
	}

	/** Sets the coordinated start once; returns false if it was already set. */
	public boolean setStartAt(UUID runId, Instant startAt) {
		return jdbc.sql("UPDATE test_run SET start_at = :at WHERE id = :id AND start_at IS NULL")
				.param("id", runId).param("at", OffsetDateTime.ofInstant(startAt, ZoneOffset.UTC)).update() == 1;
	}

	/**
	 * Running runs whose workers have not all become ready within {@code timeoutSeconds} of the run start, and on
	 * which no worker has begun load.
	 */
	public List<UUID> findStartTimedOut(int timeoutSeconds) {
		return jdbc.sql("""
				SELECT r.id FROM test_run r
				WHERE r.status = 'running' AND r.start_at IS NULL
				  AND r.started_at < now() - make_interval(secs => :timeout)
				  AND NOT EXISTS (SELECT 1 FROM test_run_worker rw WHERE rw.test_run_id = r.id
				                  AND rw.status IN ('running', 'finished'))""")
				.param("timeout", timeoutSeconds).query(UUID.class).list();
	}

	public Optional<Integer> assignedVus(UUID runId, UUID workerId) {
		return jdbc.sql("SELECT assigned_vus FROM test_run_worker WHERE test_run_id = :r AND worker_id = :w")
				.param("r", runId).param("w", workerId).query(Integer.class).optional();
	}

	public boolean hasActiveRun(UUID environmentId) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM test_run WHERE environment_id = :e AND status IN ('pending', 'running'))""")
				.param("e", environmentId).query(Boolean.class).single();
	}

	/** Passed runs in the same environment that were created before the given run, newest first. */
	public List<TestRun> findEarlierPassed(UUID environmentId, long runNumber, int limit) {
		return jdbc.sql("""
				SELECT * FROM test_run WHERE environment_id = :e AND run_number < :n AND status = 'passed'
				ORDER BY run_number DESC LIMIT :limit""")
				.param("e", environmentId).param("n", runNumber).param("limit", limit).query(run).list();
	}
}
