package com.iyensoft.loadtest.instrumentation.db;

import java.sql.Connection;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import com.iyensoft.loadtest.instrumentation.evidence.EvidenceContributor;

import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;

/**
 * Polls the application's database through the matching {@link DatabaseMonitor}, publishes the
 * latest snapshot as {@code db.server.*} meters and contributes a fresh snapshot as the
 * {@code database} evidence section. Scrapes never touch the database; they read the cached snapshot.
 */
public class DatabaseStatistics implements SmartLifecycle, EvidenceContributor {

	private static final Logger log = LoggerFactory.getLogger(DatabaseStatistics.class);

	private final DataSource dataSource;
	private final List<DatabaseMonitorProvider> providers;
	private final MeterRegistry registry;
	private final Duration pollInterval;
	private final int topStatements;
	private final int maxStatementLength;

	private final AtomicReference<DatabaseSnapshot> latest = new AtomicReference<>();
	private volatile DatabaseMonitor monitor;
	private volatile boolean metersRegistered;
	private volatile String lastError;
	private ScheduledExecutorService executor;

	public DatabaseStatistics(DataSource dataSource, List<DatabaseMonitorProvider> providers, MeterRegistry registry,
			Duration pollInterval, int topStatements, int maxStatementLength) {
		this.dataSource = dataSource;
		this.providers = List.copyOf(providers);
		this.registry = registry;
		this.pollInterval = pollInterval;
		this.topStatements = topStatements;
		this.maxStatementLength = maxStatementLength;
	}

	@Override
	public String name() {
		return "database";
	}

	@Override
	public Object evidence() throws Exception {
		DatabaseMonitor m = monitor();
		if (m == null) {
			return java.util.Map.of("error", "no DatabaseMonitor supports this database");
		}
		DatabaseSnapshot snapshot = m.snapshot(topStatements, maxStatementLength);
		latest.set(snapshot);
		return snapshot;
	}

	/** Latest polled snapshot, or {@code null} before the first successful poll. */
	public DatabaseSnapshot latest() {
		return latest.get();
	}

	public String lastError() {
		return lastError;
	}

	/** Polls once; also used by tests. Never throws. */
	public void poll() {
		try {
			DatabaseMonitor m = monitor();
			if (m == null) {
				return;
			}
			// Meters only need the summary, the statement list is evidence-only.
			latest.set(m.snapshot(0, maxStatementLength));
			registerMeters(m.system());
			lastError = null;
		} catch (Exception e) {
			if (lastError == null) {
				log.warn("Database statistics poll failed (further failures logged at debug): {}", e.toString());
			} else {
				log.debug("Database statistics poll failed", e);
			}
			lastError = e.toString();
		}
	}

	private DatabaseMonitor monitor() throws Exception {
		DatabaseMonitor m = monitor;
		if (m != null) {
			return m;
		}
		String product;
		try (Connection connection = dataSource.getConnection()) {
			product = connection.getMetaData().getDatabaseProductName();
		}
		for (DatabaseMonitorProvider provider : providers) {
			if (provider.supports(product)) {
				monitor = provider.create(dataSource);
				return monitor;
			}
		}
		if (lastError == null) {
			log.info("No DatabaseMonitorProvider supports '{}'; database server statistics disabled", product);
			lastError = "unsupported database: " + product;
		}
		return null;
	}

	private synchronized void registerMeters(String system) {
		if (metersRegistered) {
			return;
		}
		Tags tags = Tags.of("db.system", system);
		gauge("db.server.connections", tags.and("state", "active"), DatabaseSnapshot::connectionsActive,
				"Server connections executing a statement");
		gauge("db.server.connections", tags.and("state", "idle"), DatabaseSnapshot::connectionsIdle,
				"Idle server connections");
		gauge("db.server.connections", tags.and("state", "idle_in_transaction"),
				DatabaseSnapshot::connectionsIdleInTransaction, "Server connections idle inside a transaction");
		gauge("db.server.connections.max", tags, DatabaseSnapshot::connectionsMax, "Server connection limit");
		gauge("db.server.lock.waits", tags, DatabaseSnapshot::lockWaits, "Connections waiting for a lock");
		Gauge.builder("db.server.cache.hit.ratio", latest, ratio(DatabaseSnapshot::cacheHitRatio)).tags(tags)
				.description("Buffer cache hit ratio").register(registry);
		counter("db.server.transactions", tags.and("outcome", "commit"), DatabaseSnapshot::transactionsCommitted);
		counter("db.server.transactions", tags.and("outcome", "rollback"), DatabaseSnapshot::transactionsRolledBack);
		counter("db.server.deadlocks", tags, DatabaseSnapshot::deadlocks);
		counter("db.server.rows", tags.and("operation", "fetch"), DatabaseSnapshot::rowsFetched);
		counter("db.server.rows", tags.and("operation", "insert"), DatabaseSnapshot::rowsInserted);
		counter("db.server.rows", tags.and("operation", "update"), DatabaseSnapshot::rowsUpdated);
		counter("db.server.rows", tags.and("operation", "delete"), DatabaseSnapshot::rowsDeleted);
		FunctionCounter.builder("db.server.temp", latest, value(DatabaseSnapshot::tempBytes)).tags(tags)
				.baseUnit("bytes").description("Bytes spilled to temporary files").register(registry);
		metersRegistered = true;
	}

	private void gauge(String name, Tags tags, Function<DatabaseSnapshot, Long> f, String description) {
		Gauge.builder(name, latest, value(f)).tags(tags).description(description).register(registry);
	}

	private void counter(String name, Tags tags, Function<DatabaseSnapshot, Long> f) {
		FunctionCounter.builder(name, latest, value(f)).tags(tags).register(registry);
	}

	private static ToDoubleFunction<AtomicReference<DatabaseSnapshot>> value(Function<DatabaseSnapshot, Long> f) {
		return ref -> {
			DatabaseSnapshot s = ref.get();
			Long v = s == null ? null : f.apply(s);
			return v == null ? Double.NaN : v;
		};
	}

	private static ToDoubleFunction<AtomicReference<DatabaseSnapshot>> ratio(Function<DatabaseSnapshot, Double> f) {
		return ref -> {
			DatabaseSnapshot s = ref.get();
			Double v = s == null ? null : f.apply(s);
			return v == null ? Double.NaN : v;
		};
	}

	@Override
	public synchronized void start() {
		if (executor != null) {
			return;
		}
		executor = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "loadtest-db-statistics");
			t.setDaemon(true);
			return t;
		});
		long millis = Math.max(1000, pollInterval.toMillis());
		executor.scheduleWithFixedDelay(this::poll, 0, millis, TimeUnit.MILLISECONDS);
	}

	@Override
	public synchronized void stop() {
		if (executor != null) {
			executor.shutdownNow();
			executor = null;
		}
	}

	@Override
	public synchronized boolean isRunning() {
		return executor != null;
	}
}
