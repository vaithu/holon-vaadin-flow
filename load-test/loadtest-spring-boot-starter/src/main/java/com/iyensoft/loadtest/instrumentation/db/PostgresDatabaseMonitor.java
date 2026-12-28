package com.iyensoft.loadtest.instrumentation.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import com.iyensoft.loadtest.instrumentation.db.DatabaseSnapshot.StatementStatistics;

/**
 * PostgreSQL statistics from {@code pg_stat_activity}, {@code pg_stat_database} and, when the
 * extension is installed and preloaded, {@code pg_stat_statements} (PostgreSQL 13+ column names).
 * All queries are read-only catalog views.
 */
public class PostgresDatabaseMonitor implements DatabaseMonitor {

	static final String SERVER_SQL = """
			SELECT
			  (SELECT count(*) FROM pg_stat_activity a WHERE a.datname = current_database()
			     AND a.state = 'active' AND a.pid <> pg_backend_pid())                     AS active,
			  (SELECT count(*) FROM pg_stat_activity a WHERE a.datname = current_database()
			     AND a.state = 'idle')                                                     AS idle,
			  (SELECT count(*) FROM pg_stat_activity a WHERE a.datname = current_database()
			     AND a.state LIKE 'idle in transaction%')                                  AS idle_in_tx,
			  (SELECT count(*) FROM pg_stat_activity a WHERE a.datname = current_database()) AS total,
			  current_setting('max_connections')::bigint                                   AS max_connections,
			  (SELECT count(*) FROM pg_stat_activity a WHERE a.datname = current_database()
			     AND a.wait_event_type = 'Lock')                                           AS lock_waits,
			  d.xact_commit, d.xact_rollback, d.deadlocks, d.blks_hit, d.blks_read,
			  d.tup_fetched, d.tup_inserted, d.tup_updated, d.tup_deleted, d.temp_bytes
			FROM pg_stat_database d
			WHERE d.datname = current_database()
			""";

	static final String STATEMENTS_SQL = """
			SELECT s.queryid::text AS id, s.calls, s.total_exec_time, s.mean_exec_time, s.max_exec_time,
			       s.rows, s.query
			FROM pg_stat_statements s JOIN pg_database d ON d.oid = s.dbid
			WHERE d.datname = current_database()
			ORDER BY s.total_exec_time DESC
			LIMIT ?
			""";

	private final DataSource dataSource;

	public PostgresDatabaseMonitor(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	@Override
	public String system() {
		return "postgresql";
	}

	@Override
	public DatabaseSnapshot snapshot(int topStatements, int maxStatementLength) throws SQLException {
		try (Connection connection = dataSource.getConnection()) {
			try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(SERVER_SQL)) {
				if (!rs.next()) {
					throw new SQLException("pg_stat_database has no row for the current database");
				}
				long hit = rs.getLong("blks_hit");
				long read = rs.getLong("blks_read");
				Double ratio = hit + read == 0 ? null : (double) hit / (hit + read);
				Statements statements = statements(connection, topStatements, maxStatementLength);
				return new DatabaseSnapshot(system(), rs.getLong("active"), rs.getLong("idle"),
						rs.getLong("idle_in_tx"), rs.getLong("total"), rs.getLong("max_connections"),
						rs.getLong("lock_waits"), rs.getLong("xact_commit"), rs.getLong("xact_rollback"),
						rs.getLong("deadlocks"), hit, read, ratio, rs.getLong("tup_fetched"),
						rs.getLong("tup_inserted"), rs.getLong("tup_updated"), rs.getLong("tup_deleted"),
						rs.getLong("temp_bytes"), statements.available(), statements.reason(), statements.top());
			}
		}
	}

	private record Statements(boolean available, String reason, List<StatementStatistics> top) {
	}

	private static Statements statements(Connection connection, int limit, int maxLength) {
		try (Statement st = connection.createStatement();
				ResultSet rs = st.executeQuery("SELECT count(*) FROM pg_extension WHERE extname = 'pg_stat_statements'")) {
			rs.next();
			if (rs.getLong(1) == 0) {
				return new Statements(false, "extension pg_stat_statements is not installed in this database",
						List.of());
			}
		} catch (SQLException e) {
			return new Statements(false, e.getMessage(), List.of());
		}
		if (limit <= 0) {
			return new Statements(true, null, List.of());
		}
		List<StatementStatistics> top = new ArrayList<>();
		try (PreparedStatement ps = connection.prepareStatement(STATEMENTS_SQL)) {
			ps.setInt(1, limit);
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					String query = rs.getString("query");
					if (query != null && query.length() > maxLength) {
						query = query.substring(0, maxLength) + "...";
					}
					top.add(new StatementStatistics(rs.getString("id"), rs.getLong("calls"),
							rs.getDouble("total_exec_time"), rs.getDouble("mean_exec_time"),
							rs.getDouble("max_exec_time"), rs.getLong("rows"), query));
				}
			}
			return new Statements(true, null, top);
		} catch (SQLException e) {
			// Typically: installed but not in shared_preload_libraries.
			return new Statements(false, e.getMessage(), List.of());
		}
	}

	/** Supports every product name reported by the PostgreSQL JDBC driver. */
	public static class Provider implements DatabaseMonitorProvider {

		@Override
		public boolean supports(String databaseProductName) {
			return databaseProductName != null && databaseProductName.toLowerCase().contains("postgres");
		}

		@Override
		public DatabaseMonitor create(DataSource dataSource) {
			return new PostgresDatabaseMonitor(dataSource);
		}
	}
}
