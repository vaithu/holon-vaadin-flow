package com.iyensoft.loadtest.instrumentation.db;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.instrumentation.jdbc.TimedDataSource;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.observation.DefaultMeterObservationHandler;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/** JDBC timing and PostgreSQL statistics against a real PostgreSQL server. */
class PostgresInstrumentationTest {

	private static EmbeddedPostgres postgres;

	@BeforeAll
	static void start() throws Exception {
		postgres = EmbeddedPostgres.builder()
				.setServerConfig("shared_preload_libraries", "pg_stat_statements")
				.start();
		try (Connection c = postgres.getPostgresDatabase().getConnection(); Statement st = c.createStatement()) {
			st.execute("CREATE EXTENSION IF NOT EXISTS pg_stat_statements");
			st.execute("CREATE TABLE item (id int PRIMARY KEY, name text)");
		}
	}

	@AfterAll
	static void stop() throws Exception {
		postgres.close();
	}

	@Test
	void timesStatementsByOperationWithoutRecordingSql() throws Exception {
		MeterRegistry meters = new SimpleMeterRegistry();
		ObservationRegistry observations = ObservationRegistry.create();
		observations.observationConfig().observationHandler(new DefaultMeterObservationHandler(meters));
		DataSource ds = new TimedDataSource(postgres.getPostgresDatabase(), observations);

		try (Connection c = ds.getConnection()) {
			try (PreparedStatement ps = c.prepareStatement("INSERT INTO item VALUES (?, ?)")) {
				for (int i = 1; i <= 3; i++) {
					ps.setInt(1, i);
					ps.setString(2, "n" + i);
					ps.executeUpdate();
				}
			}
			try (Statement st = c.createStatement()) {
				st.executeUpdate("UPDATE item SET name = 'x' WHERE id = 1");
				try (ResultSet rs = st.executeQuery("/* comment */ SELECT count(*) FROM item")) {
					rs.next();
					assertThat(rs.getInt(1)).isEqualTo(3);
				}
				st.addBatch("DELETE FROM item WHERE id = 2");
				st.addBatch("DELETE FROM item WHERE id = 3");
				st.executeBatch();
				assertThat(st.getConnection()).isSameAs(c);
			}
			assertThat(c.isWrapperFor(Connection.class)).isTrue();
		}

		assertThat(timer(meters, "insert").count()).isEqualTo(3);
		assertThat(timer(meters, "update").count()).isEqualTo(1);
		assertThat(timer(meters, "select").count()).isEqualTo(1);
		assertThat(meters.get(TimedDataSource.OBSERVATION).tag("operation", "delete").tag("batch", "true").timer()
				.count()).isEqualTo(1);
		assertThat(meters.getMeters()).allSatisfy(m -> m.getId().getTags()
				.forEach(t -> assertThat(t.getValue()).doesNotContain("item")));
	}

	private static Timer timer(MeterRegistry meters, String operation) {
		return meters.get(TimedDataSource.OBSERVATION).tag("operation", operation).tag("batch", "false").timer();
	}

	@Test
	void snapshotsServerStatisticsAndTopStatements() throws Exception {
		DataSource ds = postgres.getPostgresDatabase();
		try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
			for (int i = 0; i < 5; i++) {
				st.executeQuery("SELECT * FROM item WHERE id = " + i).close();
			}
		}
		DatabaseSnapshot s = new PostgresDatabaseMonitor(ds).snapshot(5, 40);

		assertThat(s.system()).isEqualTo("postgresql");
		assertThat(s.connectionsTotal()).isGreaterThanOrEqualTo(1);
		assertThat(s.connectionsMax()).isGreaterThan(0);
		assertThat(s.transactionsCommitted()).isGreaterThan(0);
		assertThat(s.deadlocks()).isZero();
		assertThat(s.lockWaits()).isZero();
		assertThat(s.cacheHitRatio()).isBetween(0.0, 1.0);
		assertThat(s.statementsAvailable()).as(s.statementsUnavailableReason()).isTrue();
		assertThat(s.topStatements()).isNotEmpty().hasSizeLessThanOrEqualTo(5);
		assertThat(s.topStatements()).allSatisfy(t -> assertThat(t.statement().length()).isLessThanOrEqualTo(43));
	}

	@Test
	void reportsWhyStatementsAreUnavailable() throws Exception {
		try (Connection c = postgres.getPostgresDatabase().getConnection(); Statement st = c.createStatement()) {
			st.execute("CREATE DATABASE nostats");
		}
		DataSource other = postgres.getDatabase("postgres", "nostats");
		DatabaseSnapshot s = new PostgresDatabaseMonitor(other).snapshot(5, 100);
		assertThat(s.statementsAvailable()).isFalse();
		assertThat(s.statementsUnavailableReason()).contains("not installed");
		assertThat(s.topStatements()).isEmpty();
	}

	@Test
	void pollsIntoMetersAndEvidence() throws Exception {
		MeterRegistry meters = new SimpleMeterRegistry();
		DatabaseStatistics stats = new DatabaseStatistics(postgres.getPostgresDatabase(),
				List.of(new PostgresDatabaseMonitor.Provider()), meters, java.time.Duration.ofSeconds(15), 3, 100);
		stats.poll();

		assertThat(stats.lastError()).isNull();
		assertThat(meters.get("db.server.connections.max").tag("db.system", "postgresql").gauge().value())
				.isGreaterThan(0);
		assertThat(meters.get("db.server.transactions").tag("outcome", "commit").functionCounter().count())
				.isGreaterThan(0);
		assertThat(meters.get("db.server.cache.hit.ratio").gauge().value()).isBetween(0.0, 1.0);
		assertThat(stats.latest().topStatements()).as("meters poll skips statements").isEmpty();
		DatabaseSnapshot evidence = (DatabaseSnapshot) stats.evidence();
		assertThat(evidence.topStatements()).isNotEmpty();
	}

	@Test
	void unsupportedDatabaseDisablesStatisticsQuietly() {
		MeterRegistry meters = new SimpleMeterRegistry();
		DatabaseStatistics stats = new DatabaseStatistics(postgres.getPostgresDatabase(), List.of(),
				meters, java.time.Duration.ofSeconds(15), 3, 100);
		stats.poll();
		assertThat(stats.lastError()).startsWith("unsupported database");
		assertThat(meters.getMeters()).isEmpty();
	}
}
