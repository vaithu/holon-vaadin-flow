package com.iyensoft.loadtest.controlplane.store;

import static com.iyensoft.loadtest.controlplane.store.Rows.instant;
import static com.iyensoft.loadtest.controlplane.store.Rows.uuid;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.domain.CredentialPurpose;
import com.iyensoft.loadtest.controlplane.domain.CredentialRef;
import com.iyensoft.loadtest.controlplane.domain.Environment;
import com.iyensoft.loadtest.controlplane.domain.EnvironmentKind;
import com.iyensoft.loadtest.controlplane.domain.Tenant;
import com.iyensoft.loadtest.controlplane.service.ApplicationInput;
import com.iyensoft.loadtest.controlplane.service.CredentialInput;
import com.iyensoft.loadtest.controlplane.service.EnvironmentInput;
import com.iyensoft.loadtest.controlplane.service.TenantInput;

/** Applications under test and their environments, credential references and tenants. */
@Repository
public class ApplicationStore {

	private static final RowMapper<Application> APPLICATION = (rs, n) -> new Application(uuid(rs, "id"),
			rs.getString("app_key"), rs.getString("name"), rs.getString("description"),
			rs.getString("vaadin_version"), rs.getString("spring_boot_version"), rs.getString("java_version"),
			instant(rs, "created_at"), instant(rs, "updated_at"));

	private static final RowMapper<Environment> ENVIRONMENT = (rs, n) -> new Environment(uuid(rs, "id"),
			uuid(rs, "application_id"), rs.getString("env_key"), rs.getString("name"),
			EnvironmentKind.of(rs.getString("kind")), rs.getString("base_url"), rs.getString("evidence_url"),
			rs.getString("metrics_url"), rs.getBoolean("allow_destructive"), instant(rs, "created_at"),
			instant(rs, "updated_at"));

	private static final RowMapper<CredentialRef> CREDENTIAL = (rs, n) -> new CredentialRef(
			CredentialPurpose.of(rs.getString("purpose")), rs.getString("username"), rs.getString("secret_ref"));

	private static final RowMapper<Tenant> TENANT = (rs, n) -> new Tenant(uuid(rs, "id"), rs.getString("tenant_key"),
			rs.getString("name"), rs.getInt("user_count"));

	private final JdbcClient jdbc;

	public ApplicationStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	// ------------------------------------------------------------------ applications

	public List<Application> findAll() {
		return jdbc.sql("SELECT * FROM application ORDER BY app_key").query(APPLICATION).list();
	}

	public Optional<Application> findByKey(String key) {
		return jdbc.sql("SELECT * FROM application WHERE app_key = :key").param("key", key).query(APPLICATION)
				.optional();
	}

	public Application insert(ApplicationInput in) {
		return jdbc.sql("""
				INSERT INTO application (app_key, name, description, vaadin_version, spring_boot_version, java_version)
				VALUES (:key, :name, :description, :vaadin, :boot, :java) RETURNING *""")
				.param("key", in.key()).param("name", in.name()).param("description", in.description())
				.param("vaadin", in.vaadinVersion()).param("boot", in.springBootVersion())
				.param("java", in.javaVersion())
				.query(APPLICATION).single();
	}

	public Application update(UUID id, ApplicationInput in) {
		return jdbc.sql("""
				UPDATE application SET name = :name, description = :description, vaadin_version = :vaadin,
				       spring_boot_version = :boot, java_version = :java, updated_at = now()
				WHERE id = :id RETURNING *""")
				.param("id", id).param("name", in.name()).param("description", in.description())
				.param("vaadin", in.vaadinVersion()).param("boot", in.springBootVersion())
				.param("java", in.javaVersion())
				.query(APPLICATION).single();
	}

	public void delete(UUID id) {
		jdbc.sql("DELETE FROM application WHERE id = :id").param("id", id).update();
	}

	// ------------------------------------------------------------------ environments

	public List<Environment> findEnvironments(UUID applicationId) {
		return jdbc.sql("SELECT * FROM environment WHERE application_id = :app ORDER BY env_key")
				.param("app", applicationId).query(ENVIRONMENT).list();
	}

	public Optional<Environment> findEnvironment(UUID applicationId, String key) {
		return jdbc.sql("SELECT * FROM environment WHERE application_id = :app AND env_key = :key")
				.param("app", applicationId).param("key", key).query(ENVIRONMENT).optional();
	}

	public Optional<Environment> findEnvironment(UUID id) {
		return jdbc.sql("SELECT * FROM environment WHERE id = :id").param("id", id).query(ENVIRONMENT).optional();
	}

	public Environment insertEnvironment(UUID applicationId, EnvironmentInput in) {
		return jdbc.sql("""
				INSERT INTO environment (application_id, env_key, name, kind, base_url, evidence_url, metrics_url,
				                         allow_destructive)
				VALUES (:app, :key, :name, :kind, :base, :evidence, :metrics, :destructive) RETURNING *""")
				.param("app", applicationId).param("key", in.key()).param("name", in.name())
				.param("kind", in.kind().value()).param("base", in.baseUrl()).param("evidence", in.evidenceUrl())
				.param("metrics", in.metricsUrl()).param("destructive", in.allowDestructive())
				.query(ENVIRONMENT).single();
	}

	public Environment updateEnvironment(UUID id, EnvironmentInput in) {
		return jdbc.sql("""
				UPDATE environment SET name = :name, kind = :kind, base_url = :base, evidence_url = :evidence,
				       metrics_url = :metrics, allow_destructive = :destructive, updated_at = now()
				WHERE id = :id RETURNING *""")
				.param("id", id).param("name", in.name()).param("kind", in.kind().value())
				.param("base", in.baseUrl()).param("evidence", in.evidenceUrl()).param("metrics", in.metricsUrl())
				.param("destructive", in.allowDestructive())
				.query(ENVIRONMENT).single();
	}

	public void deleteEnvironment(UUID id) {
		jdbc.sql("DELETE FROM environment WHERE id = :id").param("id", id).update();
	}

	// ------------------------------------------------------------------ credentials (references only)

	public List<CredentialRef> findCredentials(UUID environmentId) {
		return jdbc.sql("SELECT * FROM environment_credential WHERE environment_id = :env ORDER BY purpose")
				.param("env", environmentId).query(CREDENTIAL).list();
	}

	public CredentialRef upsertCredential(UUID environmentId, CredentialPurpose purpose, CredentialInput in) {
		return jdbc.sql("""
				INSERT INTO environment_credential (environment_id, purpose, username, secret_ref)
				VALUES (:env, :purpose, :username, :ref)
				ON CONFLICT (environment_id, purpose) DO UPDATE SET username = EXCLUDED.username,
				                                                  secret_ref = EXCLUDED.secret_ref
				RETURNING *""")
				.param("env", environmentId).param("purpose", purpose.value()).param("username", in.username())
				.param("ref", in.secretRef())
				.query(CREDENTIAL).single();
	}

	public int deleteCredential(UUID environmentId, CredentialPurpose purpose) {
		return jdbc.sql("DELETE FROM environment_credential WHERE environment_id = :env AND purpose = :purpose")
				.param("env", environmentId).param("purpose", purpose.value()).update();
	}

	// ------------------------------------------------------------------ tenants

	public List<Tenant> findTenants(UUID environmentId) {
		return jdbc.sql("SELECT * FROM tenant WHERE environment_id = :env ORDER BY tenant_key")
				.param("env", environmentId).query(TENANT).list();
	}

	public Tenant upsertTenant(UUID environmentId, TenantInput in) {
		return jdbc.sql("""
				INSERT INTO tenant (environment_id, tenant_key, name, user_count) VALUES (:env, :key, :name, :users)
				ON CONFLICT (environment_id, tenant_key) DO UPDATE SET name = EXCLUDED.name,
				                                                     user_count = EXCLUDED.user_count
				RETURNING *""")
				.param("env", environmentId).param("key", in.key()).param("name", in.name())
				.param("users", in.userCount())
				.query(TENANT).single();
	}

	public int deleteTenant(UUID environmentId, String key) {
		return jdbc.sql("DELETE FROM tenant WHERE environment_id = :env AND tenant_key = :key")
				.param("env", environmentId).param("key", key).update();
	}
}
