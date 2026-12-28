package com.iyensoft.loadtest.instrumentation.db;

import java.sql.SQLException;

/**
 * Reads server-side statistics of one database product. Implementations exist per product (the
 * starter ships PostgreSQL); others (MySQL, SQL Server, ...) plug in through a
 * {@link DatabaseMonitorProvider} bean without changing the rest of the platform.
 */
public interface DatabaseMonitor {

	/** OpenTelemetry {@code db.system} value, e.g. {@code postgresql}. */
	String system();

	/**
	 * Reads the current statistics. Must be read-only and cheap enough to run every few seconds.
	 *
	 * @param topStatements      maximum number of statements to report
	 * @param maxStatementLength statement text is truncated to this many characters
	 */
	DatabaseSnapshot snapshot(int topStatements, int maxStatementLength) throws SQLException;
}
