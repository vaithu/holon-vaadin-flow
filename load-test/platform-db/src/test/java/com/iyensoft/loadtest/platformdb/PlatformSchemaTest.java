package com.iyensoft.loadtest.platformdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Applies the real platform migrations and the app-db monitoring script to a real PostgreSQL 18 server.
 */
class PlatformSchemaTest {

	private static EmbeddedPostgres postgres;

	@BeforeAll
	static void startAndMigrate() throws IOException {
		postgres = EmbeddedPostgres.builder()
				.setServerConfig("shared_preload_libraries", "pg_stat_statements")
				.start();
		int applied = flyway().migrate().migrationsExecuted;
		assertEquals(7, applied, "all migrations applied on an empty database");
	}

	@AfterAll
	static void stop() throws IOException {
		if (postgres != null) {
			postgres.close();
		}
	}

	private static Flyway flyway() {
		return Flyway.configure()
				.dataSource(postgres.getPostgresDatabase())
				.schemas("platform")
				.defaultSchema("platform")
				.locations("classpath:db/migration")
				.load();
	}

	private static Connection connect() throws SQLException {
		Connection connection = postgres.getPostgresDatabase().getConnection();
		try (Statement st = connection.createStatement()) {
			st.execute("SET search_path TO platform");
		}
		return connection;
	}

	@Test
	void secondMigrateIsANoOpAndValidates() {
		assertEquals(0, flyway().migrate().migrationsExecuted);
		flyway().validate();
	}

	@Test
	void allSpecEntitiesExist() throws SQLException {
		Set<String> tables = new HashSet<>();
		try (Connection c = connect(); Statement st = c.createStatement();
				ResultSet rs = st.executeQuery(
						"SELECT table_name FROM information_schema.tables WHERE table_schema = 'platform'")) {
			while (rs.next()) {
				tables.add(rs.getString(1));
			}
		}
		for (String expected : new String[] { "application", "environment", "environment_credential", "tenant",
				"scenario", "scenario_version", "workload_profile", "worker", "test_run", "test_run_scenario",
				"test_run_worker", "metric_definition", "run_metric", "run_evidence", "run_comparison", "report" }) {
			assertTrue(tables.contains(expected), "missing table " + expected + " in " + tables);
		}
	}

	@Test
	void metricDefinitionsAreSeeded() throws SQLException {
		try (Connection c = connect(); Statement st = c.createStatement();
				ResultSet rs = st.executeQuery(
						"SELECT count(*) FROM metric_definition WHERE metric_key IN "
								+ "('vaadin_uidl_duration', 'business_outcome_ok', 'worker_cpu_usage', 'browser_workflow_ok')")) {
			rs.next();
			assertEquals(4, rs.getInt(1));
		}
	}

	@Test
	void constraintsProtectSafetyRulesAndHistory() throws SQLException {
		try (Connection c = connect(); Statement st = c.createStatement()) {
			c.setAutoCommit(false);
			try {
				st.execute("INSERT INTO application (id, app_key, name) "
						+ "VALUES ('00000000-0000-0000-0000-000000000001', 'crm', 'CRM')");

				// Production can never allow destructive scenarios.
				assertSqlState("23514", () -> st.execute(
						"INSERT INTO environment (application_id, env_key, name, kind, base_url, allow_destructive) "
								+ "VALUES ('00000000-0000-0000-0000-000000000001', 'prod', 'Prod', 'production', "
								+ "'https://x', true)"),
						c);

				st.execute("INSERT INTO environment (id, application_id, env_key, name, kind, base_url) "
						+ "VALUES ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', "
						+ "'local', 'Local', 'local', 'http://localhost:8080')");

				// Credentials are references only; a raw password is rejected.
				assertSqlState("23514", () -> st.execute(
						"INSERT INTO environment_credential (environment_id, purpose, secret_ref) "
								+ "VALUES ('00000000-0000-0000-0000-000000000002', 'test-users', 'hunter2')"),
						c);
				st.execute("INSERT INTO environment_credential (environment_id, purpose, username, secret_ref) "
						+ "VALUES ('00000000-0000-0000-0000-000000000002', 'test-users', 'user', "
						+ "'docker-secret:crm_test_password')");

				// Scenario versions are immutable.
				st.execute("INSERT INTO scenario (id, application_id, scenario_key, name) "
						+ "VALUES ('00000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000001', "
						+ "'customer-edit', 'Customer edit')");
				st.execute("INSERT INTO scenario_version (scenario_id, version, definition) "
						+ "VALUES ('00000000-0000-0000-0000-000000000003', 1, '{\"steps\":[]}')");
				assertSqlState("P0001", () -> st.execute("UPDATE scenario_version SET definition = '{}'"), c);

				// A run cannot be compared with itself, and must finish after it starts.
				st.execute("INSERT INTO test_run (id, environment_id, configuration) "
						+ "VALUES ('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000002', '{}')");
				assertSqlState("23514", () -> st.execute(
						"INSERT INTO run_comparison (baseline_run_id, candidate_run_id, result) VALUES "
								+ "('00000000-0000-0000-0000-000000000004', '00000000-0000-0000-0000-000000000004', '{}')"),
						c);
				assertSqlState("23514", () -> st.execute(
						"UPDATE test_run SET started_at = now(), finished_at = now() - interval '1 minute'"), c);

				// Run metrics must reference known metric definitions.
				assertSqlState("23503", () -> st.execute(
						"INSERT INTO run_metric (test_run_id, metric_key, stat, value) "
								+ "VALUES ('00000000-0000-0000-0000-000000000004', 'no_such_metric', 'p95', 1)"),
						c);
				st.execute("INSERT INTO run_metric (test_run_id, metric_key, scope, stat, value) "
						+ "VALUES ('00000000-0000-0000-0000-000000000004', 'vaadin_uidl_duration', 'run', 'p95', 563)");
			} finally {
				c.rollback();
			}
		}
	}

	/**
	 * Executes docker/app-db/sql/monitoring.sql (with its psql variables substituted) and verifies the monitoring
	 * role can read pg_stat_statements but not application data.
	 */
	@Test
	void appDbMonitoringScriptGrantsStatisticsOnly() throws Exception {
		String sql = Files.readString(Path.of("..", "docker", "app-db", "sql", "monitoring.sql"))
				.replace(":\"monitor_user\"", "\"crm_monitor\"")
				.replace(":'monitor_password'", "'test-only-password'");
		try (Connection c = postgres.getPostgresDatabase().getConnection(); Statement st = c.createStatement()) {
			st.execute("CREATE DATABASE appdb");
		}
		try (Connection c = postgres.getDatabase("postgres", "appdb").getConnection(); Statement st = c.createStatement()) {
			st.execute(sql);
			st.execute("CREATE TABLE customer (id int, name text)");
			st.execute("SELECT count(*) FROM customer");
		}
		try (Connection c = postgres.getDatabase("crm_monitor", "appdb").getConnection();
				Statement st = c.createStatement()) {
			try (ResultSet rs = st.executeQuery("SELECT count(*) FROM pg_stat_statements")) {
				rs.next();
				assertTrue(rs.getLong(1) > 0, "monitoring role sees tracked statements");
			}
			// Same shape as postgres-exporter v0.21.1's PG17+ stat_statements collector query.
			try (ResultSet rs = st.executeQuery("SELECT pg_get_userbyid(userid), pg_database.datname, "
					+ "pg_stat_statements.queryid, calls, total_exec_time / 1000.0, shared_blk_read_time / 1000.0 "
					+ "FROM pg_stat_statements(false) JOIN pg_database ON pg_database.oid = pg_stat_statements.dbid "
					+ "WHERE pg_database.datname = 'appdb'")) {
				assertTrue(rs.next(), "exporter query returns application statements");
			}
			SQLException denied = assertThrows(SQLException.class, () -> st.executeQuery("SELECT * FROM customer"));
			assertEquals("42501", denied.getSQLState(), "monitoring role must not read application tables");
		}
	}

	@FunctionalInterface
	private interface SqlAction {
		void run() throws SQLException;
	}

	private static void assertSqlState(String expected, SqlAction action, Connection c) throws SQLException {
		var savepoint = c.setSavepoint();
		SQLException e = assertThrows(SQLException.class, action::run);
		assertEquals(expected, e.getSQLState(), e.getMessage());
		c.rollback(savepoint);
	}
}
