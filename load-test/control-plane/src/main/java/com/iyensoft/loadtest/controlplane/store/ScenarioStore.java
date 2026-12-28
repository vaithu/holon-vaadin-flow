package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;
import static com.iyensoft.loadtest.controlplane.store.Rows.nullableInt;
import static com.iyensoft.loadtest.controlplane.store.Rows.uuid;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.iyensoft.loadtest.controlplane.domain.Scenario;
import com.iyensoft.loadtest.controlplane.domain.ScenarioVersion;
import com.iyensoft.loadtest.controlplane.service.ScenarioInput;
import com.iyensoft.loadtest.controlplane.service.ScenarioVersionInput;

/** Scenarios and their append-only versions (the database trigger forbids updating a version). */
@Repository
public class ScenarioStore {

	private static final String SELECT_SCENARIO = """
			SELECT s.*, (SELECT max(v.version) FROM scenario_version v WHERE v.scenario_id = s.id) AS latest_version
			FROM scenario s""";

	private static final RowMapper<Scenario> SCENARIO = (rs, n) -> new Scenario(uuid(rs, "id"),
			uuid(rs, "application_id"), rs.getString("scenario_key"), rs.getString("name"),
			rs.getString("description"), rs.getBoolean("modifies_data"), instant(rs, "created_at"),
			nullableInt(rs, "latest_version"));

	private final JdbcClient jdbc;
	private final Rows rows;
	private final RowMapper<ScenarioVersion> version;

	public ScenarioStore(JdbcClient jdbc, Rows rows) {
		this.jdbc = jdbc;
		this.rows = rows;
		this.version = (rs, n) -> new ScenarioVersion(uuid(rs, "id"), uuid(rs, "scenario_id"), rs.getInt("version"),
				rs.getInt("format_version"), rows.json(rs, "definition"), rs.getString("converter_id"),
				rs.getString("converter_version"), rs.getString("har_sha256"), rs.getString("script_sha256"),
				instant(rs, "created_at"), rs.getString("created_by"));
	}

	public List<Scenario> findByApplication(UUID applicationId) {
		return jdbc.sql(SELECT_SCENARIO + " WHERE s.application_id = :app ORDER BY s.scenario_key")
				.param("app", applicationId).query(SCENARIO).list();
	}

	public Optional<Scenario> findByKey(UUID applicationId, String key) {
		return jdbc.sql(SELECT_SCENARIO + " WHERE s.application_id = :app AND s.scenario_key = :key")
				.param("app", applicationId).param("key", key).query(SCENARIO).optional();
	}

	public Optional<Scenario> findById(UUID id) {
		return jdbc.sql(SELECT_SCENARIO + " WHERE s.id = :id").param("id", id).query(SCENARIO).optional();
	}

	public Scenario insert(UUID applicationId, ScenarioInput in) {
		UUID id = jdbc.sql("""
				INSERT INTO scenario (application_id, scenario_key, name, description, modifies_data)
				VALUES (:app, :key, :name, :description, :modifies) RETURNING id""")
				.param("app", applicationId).param("key", in.key()).param("name", in.name())
				.param("description", in.description())
				.param("modifies", in.modifiesData() == null || in.modifiesData())
				.query(UUID.class).single();
		return findById(id).orElseThrow();
	}

	public Scenario update(UUID id, ScenarioInput in) {
		jdbc.sql("UPDATE scenario SET name = :name, description = :description, modifies_data = :modifies "
				+ "WHERE id = :id")
				.param("id", id).param("name", in.name()).param("description", in.description())
				.param("modifies", in.modifiesData() == null || in.modifiesData())
				.update();
		return findById(id).orElseThrow();
	}

	public void delete(UUID id) {
		jdbc.sql("DELETE FROM scenario WHERE id = :id").param("id", id).update();
	}

	public List<ScenarioVersion> findVersions(UUID scenarioId) {
		return jdbc.sql("SELECT * FROM scenario_version WHERE scenario_id = :s ORDER BY version DESC")
				.param("s", scenarioId).query(version).list();
	}

	public Optional<ScenarioVersion> findVersion(UUID scenarioId, int number) {
		return jdbc.sql("SELECT * FROM scenario_version WHERE scenario_id = :s AND version = :v")
				.param("s", scenarioId).param("v", number).query(version).optional();
	}

	/** Takes the next version number under a row lock on the scenario, so concurrent adds never collide. */
	public ScenarioVersion insertVersion(UUID scenarioId, int formatVersion, ScenarioVersionInput in,
			String createdBy) {
		jdbc.sql("SELECT id FROM scenario WHERE id = :s FOR UPDATE").param("s", scenarioId).query(UUID.class)
				.single();
		return jdbc.sql("""
				INSERT INTO scenario_version (scenario_id, version, format_version, definition, converter_id,
				                              converter_version, har_sha256, script_sha256, created_by)
				VALUES (:s, (SELECT coalesce(max(version), 0) + 1 FROM scenario_version WHERE scenario_id = :s),
				        :format, CAST(:definition AS jsonb), :converter, :converterVersion, :har, :script, :by)
				RETURNING *""")
				.param("s", scenarioId).param("format", formatVersion)
				.param("definition", rows.text(in.definition())).param("converter", in.converterId())
				.param("converterVersion", in.converterVersion()).param("har", in.harSha256())
				.param("script", in.scriptSha256()).param("by", createdBy)
				.query(version).single();
	}

	/** True when any run references a version of this scenario (history must stay intact). */
	public boolean usedByRuns(UUID scenarioId) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM test_run_scenario trs JOIN scenario_version v
				               ON v.id = trs.scenario_version_id WHERE v.scenario_id = :s)""")
				.param("s", scenarioId).query(Boolean.class).single();
	}
}
