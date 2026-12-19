package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;
import static com.iyensoft.loadtest.controlplane.store.Rows.uuid;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.iyensoft.loadtest.controlplane.domain.ScenarioArtifact;
import com.iyensoft.loadtest.controlplane.service.ArtifactUpload;

/** Files of scenario versions; content is only loaded when a single artifact is downloaded. */
@Repository
public class ArtifactStore {

	public record Content(ScenarioArtifact artifact, byte[] bytes) {
	}

	private static final String COLUMNS = "id, scenario_version_id, name, media_type, size_bytes, sha256, created_at";

	private static final RowMapper<ScenarioArtifact> ARTIFACT = (rs, n) -> new ScenarioArtifact(uuid(rs, "id"),
			uuid(rs, "scenario_version_id"), rs.getString("name"), rs.getString("media_type"),
			rs.getLong("size_bytes"), rs.getString("sha256"), instant(rs, "created_at"));

	private final JdbcClient jdbc;

	public ArtifactStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void insert(UUID versionId, ArtifactUpload upload) {
		jdbc.sql("""
				INSERT INTO scenario_artifact (scenario_version_id, name, media_type, size_bytes, sha256, content)
				VALUES (:v, :name, :type, :size, :sha, :content)""")
				.param("v", versionId).param("name", upload.name()).param("type", upload.mediaType())
				.param("size", (long) upload.content().length).param("sha", upload.sha256())
				.param("content", upload.content()).update();
	}

	public List<ScenarioArtifact> findByVersion(UUID versionId) {
		return jdbc.sql("SELECT " + COLUMNS + " FROM scenario_artifact WHERE scenario_version_id = :v ORDER BY name")
				.param("v", versionId).query(ARTIFACT).list();
	}

	public Optional<Content> findContent(UUID versionId, String name) {
		return jdbc.sql("SELECT " + COLUMNS + ", content FROM scenario_artifact "
				+ "WHERE scenario_version_id = :v AND name = :name")
				.param("v", versionId).param("name", name)
				.query((rs, n) -> new Content(ARTIFACT.mapRow(rs, n), rs.getBytes("content"))).optional();
	}
}
