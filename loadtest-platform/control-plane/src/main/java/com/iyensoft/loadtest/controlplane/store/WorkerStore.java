package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;
import static com.iyensoft.loadtest.controlplane.store.Rows.nullableInt;
import static com.iyensoft.loadtest.controlplane.store.Rows.uuid;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.iyensoft.loadtest.controlplane.domain.Worker;
import com.iyensoft.loadtest.controlplane.domain.WorkerKind;
import com.iyensoft.loadtest.controlplane.domain.WorkerStatus;
import com.iyensoft.loadtest.controlplane.service.WorkerRegistration;

import tools.jackson.databind.JsonNode;

@Repository
public class WorkerStore {

	private final JdbcClient jdbc;
	private final Rows rows;
	private final RowMapper<Worker> mapper;

	public WorkerStore(JdbcClient jdbc, Rows rows) {
		this.jdbc = jdbc;
		this.rows = rows;
		this.mapper = (rs, n) -> new Worker(uuid(rs, "id"), rs.getString("name"), WorkerKind.of(rs.getString("kind")),
				rs.getString("host"), rs.getString("tool_version"), nullableInt(rs, "max_vus"),
				rows.json(rs, "labels"), WorkerStatus.of(rs.getString("status")), rows.json(rs, "last_health"),
				instant(rs, "registered_at"), instant(rs, "last_heartbeat_at"));
	}

	public List<Worker> findAll() {
		return jdbc.sql("SELECT * FROM worker ORDER BY name").query(mapper).list();
	}

	public Optional<Worker> findById(UUID id) {
		return jdbc.sql("SELECT * FROM worker WHERE id = :id").param("id", id).query(mapper).optional();
	}

	/** Re-registration (e.g. after a restart) updates the worker but keeps it busy if it holds an assignment. */
	public Worker register(WorkerRegistration in) {
		return jdbc.sql("""
				INSERT INTO worker (name, kind, host, tool_version, max_vus, labels, status, last_heartbeat_at)
				VALUES (:name, :kind, :host, :tool, :max, CAST(:labels AS jsonb), 'online', now())
				ON CONFLICT (name) DO UPDATE SET kind = EXCLUDED.kind, host = EXCLUDED.host,
				       tool_version = EXCLUDED.tool_version, max_vus = EXCLUDED.max_vus, labels = EXCLUDED.labels,
				       status = CASE WHEN worker.status = 'busy' THEN 'busy' ELSE 'online' END,
				       last_heartbeat_at = now()
				RETURNING *""")
				.param("name", in.name()).param("kind", in.kind().value()).param("host", in.host())
				.param("tool", in.toolVersion()).param("max", in.maxVus())
				.param("labels", in.labels() == null ? "{}" : rows.text(in.labels()))
				.query(mapper).single();
	}

	public Optional<Worker> heartbeat(UUID id, boolean healthy, JsonNode health) {
		return jdbc.sql("""
				UPDATE worker SET last_heartbeat_at = now(), last_health = CAST(:health AS jsonb),
				       status = CASE WHEN NOT :healthy THEN 'unhealthy'
				                     WHEN status = 'busy' THEN 'busy' ELSE 'online' END
				WHERE id = :id RETURNING *""")
				.param("id", id).param("healthy", healthy).param("health", rows.text(health))
				.query(mapper).optional();
	}

	/** Online workers of a kind with a heartbeat newer than the timeout, locked for allocation. */
	public List<Worker> lockAvailable(WorkerKind kind, int heartbeatTimeoutSeconds) {
		return jdbc.sql("""
				SELECT * FROM worker WHERE kind = :kind AND status = 'online'
				   AND last_heartbeat_at > now() - make_interval(secs => :timeout)
				ORDER BY name FOR UPDATE""")
				.param("kind", kind.value()).param("timeout", heartbeatTimeoutSeconds).query(mapper).list();
	}

	public void setStatus(Collection<UUID> ids, WorkerStatus from, WorkerStatus to) {
		if (ids.isEmpty()) {
			return;
		}
		jdbc.sql("UPDATE worker SET status = :to WHERE id IN (:ids) AND status = :from")
				.param("ids", ids).param("from", from.value()).param("to", to.value()).update();
	}

	/** Marks workers whose heartbeat is older than the timeout as offline; returns their ids. */
	public List<UUID> markStaleOffline(int heartbeatTimeoutSeconds) {
		return jdbc.sql("""
				UPDATE worker SET status = 'offline'
				WHERE status <> 'offline'
				  AND (last_heartbeat_at IS NULL OR last_heartbeat_at < now() - make_interval(secs => :timeout))
				RETURNING id""")
				.param("timeout", heartbeatTimeoutSeconds).query(UUID.class).list();
	}

	public int deleteOffline(UUID id) {
		return jdbc.sql("""
				DELETE FROM worker WHERE id = :id AND status = 'offline'
				   AND NOT EXISTS (SELECT 1 FROM test_run_worker WHERE worker_id = :id)""")
				.param("id", id).update();
	}
}
