package com.iyensoft.loadtest.instrumentation.db;

import java.util.List;

/**
 * Point-in-time database server statistics for the application's database. Counters are cumulative
 * since the server's statistics were last reset; a field is {@code null} when the database product
 * does not provide it.
 *
 * @param system                 database system name (OpenTelemetry {@code db.system} value)
 * @param connectionsActive      server connections executing a statement (excluding the monitor's own)
 * @param connectionsIdle        idle server connections
 * @param connectionsIdleInTransaction connections idle inside an open transaction
 * @param connectionsTotal       all server connections to the application's database
 * @param connectionsMax         server-wide connection limit
 * @param lockWaits              connections currently waiting for a lock
 * @param transactionsCommitted  committed transactions
 * @param transactionsRolledBack rolled back transactions
 * @param deadlocks              deadlocks detected
 * @param blocksHit              buffer cache hits
 * @param blocksRead             blocks read from disk / OS cache
 * @param cacheHitRatio          {@code blocksHit / (blocksHit + blocksRead)}
 * @param rowsFetched            rows fetched by queries
 * @param rowsInserted           rows inserted
 * @param rowsUpdated            rows updated
 * @param rowsDeleted            rows deleted
 * @param tempBytes              bytes written to temporary files (sorts/hashes spilling to disk)
 * @param statementsAvailable    whether per-statement statistics are available
 * @param statementsUnavailableReason why per-statement statistics are unavailable, else {@code null}
 * @param topStatements          most expensive statements by total execution time
 */
public record DatabaseSnapshot(String system, Long connectionsActive, Long connectionsIdle,
		Long connectionsIdleInTransaction, Long connectionsTotal, Long connectionsMax, Long lockWaits,
		Long transactionsCommitted, Long transactionsRolledBack, Long deadlocks, Long blocksHit, Long blocksRead,
		Double cacheHitRatio, Long rowsFetched, Long rowsInserted, Long rowsUpdated, Long rowsDeleted,
		Long tempBytes, boolean statementsAvailable, String statementsUnavailableReason,
		List<StatementStatistics> topStatements) {

	/**
	 * Per-statement statistics. The statement text is the database's normalised form (literals
	 * replaced by placeholders where the product supports it), truncated to the configured length.
	 */
	public record StatementStatistics(String id, long calls, double totalMillis, double meanMillis,
			double maxMillis, long rows, String statement) {
	}
}
