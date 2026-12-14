package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;
import static com.iyensoft.loadtest.controlplane.store.Rows.uuid;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.iyensoft.loadtest.controlplane.domain.ProfileKind;
import com.iyensoft.loadtest.controlplane.domain.WorkloadProfile;
import com.iyensoft.loadtest.controlplane.service.ProfileInput;

@Repository
public class ProfileStore {

	private final JdbcClient jdbc;
	private final Rows rows;
	private final RowMapper<WorkloadProfile> mapper;

	public ProfileStore(JdbcClient jdbc, Rows rows) {
		this.jdbc = jdbc;
		this.rows = rows;
		this.mapper = (rs, n) -> new WorkloadProfile(uuid(rs, "id"), rs.getString("profile_key"),
				rs.getString("name"), ProfileKind.of(rs.getString("kind")), rs.getInt("format_version"),
				rows.json(rs, "definition"), rs.getBoolean("builtin"), instant(rs, "created_at"),
				instant(rs, "updated_at"));
	}

	public List<WorkloadProfile> findAll() {
		return jdbc.sql("SELECT * FROM workload_profile ORDER BY builtin DESC, profile_key").query(mapper).list();
	}

	public Optional<WorkloadProfile> findByKey(String key) {
		return jdbc.sql("SELECT * FROM workload_profile WHERE profile_key = :key").param("key", key).query(mapper)
				.optional();
	}

	public WorkloadProfile insert(ProfileInput in, int formatVersion) {
		return jdbc.sql("""
				INSERT INTO workload_profile (profile_key, name, kind, format_version, definition)
				VALUES (:key, :name, :kind, :format, CAST(:definition AS jsonb)) RETURNING *""")
				.param("key", in.key()).param("name", in.name()).param("kind", in.kind().value())
				.param("format", formatVersion).param("definition", rows.text(in.definition()))
				.query(mapper).single();
	}

	public WorkloadProfile update(UUID id, ProfileInput in, int formatVersion) {
		return jdbc.sql("""
				UPDATE workload_profile SET name = :name, kind = :kind, format_version = :format,
				       definition = CAST(:definition AS jsonb), updated_at = now()
				WHERE id = :id RETURNING *""")
				.param("id", id).param("name", in.name()).param("kind", in.kind().value())
				.param("format", formatVersion).param("definition", rows.text(in.definition()))
				.query(mapper).single();
	}

	public void delete(UUID id) {
		jdbc.sql("DELETE FROM workload_profile WHERE id = :id").param("id", id).update();
	}
}
