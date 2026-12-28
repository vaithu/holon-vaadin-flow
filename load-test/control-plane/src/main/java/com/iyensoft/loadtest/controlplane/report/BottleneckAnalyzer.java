package com.iyensoft.loadtest.controlplane.report;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.iyensoft.loadtest.controlplane.domain.RunWorker;
import com.iyensoft.loadtest.controlplane.report.EvidenceDelta.StatementDelta;
import com.iyensoft.loadtest.controlplane.report.Finding.Severity;

import tools.jackson.databind.JsonNode;

/**
 * Evidence-based bottleneck diagnosis (spec section 12). Each rule fires only when the values it needs were
 * measured and crossed a stated threshold; missing data never produces a finding, it is listed in
 * {@link #notAssessed(ReportData)} instead.
 */
public final class BottleneckAnalyzer {

	public static final double HTTP_ERROR_WARN = 0.001;
	public static final double HTTP_ERROR_CRITICAL = 0.01;
	public static final double CHECKS_MIN = 0.99;
	public static final double OUTCOME_CRITICAL = 0.99;
	public static final double UIDL_P95_WARN_MS = 1000;
	public static final double WORKER_P95_SPREAD = 1.5;
	public static final double WORKER_P95_SPREAD_MIN_MS = 50;
	public static final double GC_OVERHEAD_WARN = 0.05;
	public static final double GC_OVERHEAD_CRITICAL = 0.10;
	public static final double HEAP_POST_GC_WARN = 0.70;
	public static final double HEAP_PROJECTION_WARN = 0.70;
	public static final double UI_STATE_MEAN_WARN_BYTES = 256 * 1024;
	public static final double RETAINED_SESSIONS_FACTOR = 2;
	public static final double DB_CONNECTIONS_WARN = 0.80;
	public static final double SLOW_SQL_MEAN_MS = 50;
	public static final double DOMINANT_SQL_SHARE = 0.40;
	public static final long DOMINANT_SQL_MIN_CALLS = 100;
	public static final double CACHE_HIT_MIN = 0.99;
	public static final double CACHE_MIN_BLOCKS = 1000;
	public static final double ROLLBACK_WARN = 0.01;
	public static final double LCP_P95_WARN_MS = 2500;
	public static final double TENANT_P95_SPREAD = 1.5;
	public static final double TENANT_P95_SPREAD_MIN_MS = 50;
	public static final double CLIENT_SERVER_RATIO = 3;
	public static final double CLIENT_SERVER_GAP_MS = 200;

	private BottleneckAnalyzer() {
	}

	public static List<Finding> analyze(ReportData data, ReportOptions options) {
		List<Finding> out = new ArrayList<>();
		MetricIndex m = data.index();
		EvidenceDelta e = data.evidence();
		loadGenerator(data, m, out);
		errors(m, out);
		latency(m, out);
		timing(m, e, out);
		invariants(e, out);
		services(e, out);
		jvm(data, e, out);
		vaadin(data, e, options, out);
		database(e, out);
		browser(m, out);
		out.sort(Comparator.comparing(Finding::severity));
		return List.copyOf(out);
	}

	/** Areas the analysis could not cover for lack of data, so a clean report is not mistaken for a clean bill. */
	public static List<String> notAssessed(ReportData data) {
		List<String> out = new ArrayList<>();
		EvidenceDelta e = data.evidence();
		if (!e.hasAfter()) {
			out.add("server side (JVM, Vaadin, PostgreSQL): no 'after' evidence was captured");
		} else {
			if (!e.hasBoth()) {
				out.add("run-interval deltas (GC time, SQL, deadlocks): no 'before' evidence was captured");
			}
			if (e.afterNode("jvm") == null) {
				out.add("JVM: evidence has no 'jvm' section");
			}
			if (e.afterNode("vaadin") == null) {
				out.add("Vaadin sessions: evidence has no 'vaadin' section");
			}
			if (e.afterNode("sessionMemory.heapPerSessionEstimateBytes") == null) {
				out.add("session memory: no per-session heap estimate in evidence");
			}
			if (e.afterNode("database") == null || e.afterNode("database.error") != null) {
				out.add("PostgreSQL: evidence has no usable 'database' section");
			} else if (!Boolean.TRUE.equals(bool(e.afterNode("database.statementsAvailable")))) {
				out.add("slow SQL: pg_stat_statements unavailable on the target database");
			}
			if (e.invariants().isEmpty()) {
				out.add("data consistency: no evidence section publishes 'invariants' (application-defined checks)");
			}
		}
		out.add("connection pool (HikariCP), servlet threads, CPU, network and disk I/O: time series live in "
				+ "Prometheus/Grafana and are not part of stored run results");
		if (data.workers().stream().noneMatch(w -> w.health() != null && w.health().has("capacity"))) {
			out.add("load generator capacity: workers reported no capacity samples");
		}
		return List.copyOf(out);
	}

	// ------------------------------------------------------------------ rules

	private static void loadGenerator(ReportData data, MetricIndex m, List<Finding> out) {
		List<String> saturated = new ArrayList<>();
		Map<String, Object> ev = new LinkedHashMap<>();
		for (RunWorker w : data.workers()) {
			JsonNode c = w.health() == null ? null : w.health().get("capacity");
			if (c != null && c.path("saturated").asBoolean(false)) {
				saturated.add(w.workerName());
				List<String> reasons = new ArrayList<>();
				c.path("saturationReasons").forEach(r -> reasons.add(r.asString()));
				ev.put(w.workerName(), Map.of("assignedVus", w.assignedVus(), "cpuP90", c.path("cpuP90").asDouble(),
						"recommendedMaxVus", c.path("recommendedMaxVus").asInt(), "reasons", String.join("; ", reasons)));
			}
		}
		if (!saturated.isEmpty()) {
			out.add(new Finding("generator-saturated", Severity.WARNING, "load-generator",
					saturated.size() + " of " + data.workers().size()
							+ " load generators were saturated; response times may include client-side queuing",
					ev, "worker CPU p90 or memory above the worker's capacity threshold",
					"Re-run with more workers or with each worker's maxVus at or below its recommendedMaxVus before "
							+ "drawing conclusions about the application."));
		}
		Double dropped = m.run("dropped_iterations", "count");
		if (dropped != null && dropped > 0) {
			out.add(new Finding("dropped-iterations", Severity.WARNING, "load-generator",
					"k6 dropped " + fmt(dropped) + " iterations; the requested arrival rate was not achieved",
					ev("droppedIterations", dropped), "> 0",
					"Raise preAllocatedVUs/maxVUs or add workers so the configured arrival rate is actually offered."));
		}
		List<String> workerScopes = m.topLevelScopes(MetricIndex.WORKER_PREFIX);
		Map<String, Object> p95s = new LinkedHashMap<>();
		double min = Double.MAX_VALUE;
		double max = 0;
		for (String s : workerScopes) {
			Double p95 = m.get("http_req_duration", s, "p95");
			if (p95 != null) {
				p95s.put(s.substring(MetricIndex.WORKER_PREFIX.length()), round(p95));
				min = Math.min(min, p95);
				max = Math.max(max, p95);
			}
		}
		if (p95s.size() >= 2 && min > 0 && max / min > WORKER_P95_SPREAD && max - min > WORKER_P95_SPREAD_MIN_MS) {
			out.add(new Finding("uneven-distribution", Severity.WARNING, "load-generator",
					"Response times differ markedly between load generators (p95 " + fmt(min) + " to " + fmt(max)
							+ " ms)",
					ev("p95ByWorkerMs", p95s), "max/min worker p95 > " + WORKER_P95_SPREAD + " and > "
							+ fmt(WORKER_P95_SPREAD_MIN_MS) + " ms apart",
					"Check the slower generators' CPU and network path to the target; uneven paths skew the merged "
							+ "percentiles."));
		}
	}

	private static void errors(MetricIndex m, List<Finding> out) {
		Double failed = m.run("http_req_failed", "rate");
		if (failed != null && failed > HTTP_ERROR_WARN) {
			Severity s = failed > HTTP_ERROR_CRITICAL ? Severity.CRITICAL : Severity.WARNING;
			out.add(new Finding("http-errors", s, "errors", "HTTP error rate " + pct(failed),
					ev("httpReqFailedRate", failed, "requests", m.run("http_reqs", "count")),
					"> " + pct(HTTP_ERROR_WARN) + " (critical > " + pct(HTTP_ERROR_CRITICAL) + ")",
					"Inspect the application log and k6 output for the failing requests before interpreting latency."));
		}
		Double checks = m.run("checks", "rate");
		if (checks != null && checks < CHECKS_MIN) {
			out.add(new Finding("check-failures", Severity.WARNING, "errors", "Only " + pct(checks)
					+ " of k6 checks passed", ev("checksRate", checks, "checks", m.run("checks", "count")),
					"< " + pct(CHECKS_MIN), "Identify the failing checks in the worker output; they usually point to "
							+ "unexpected responses under load."));
		}
		outcome(m, "business_outcome_ok", "business-outcome", "protocol", out);
		outcome(m, "browser_workflow_ok", "browser-workflow", "browser", out);
		Double uidlOk = m.run("vaadin_uidl_ok", "rate");
		Double appErrors = m.run("vaadin_app_errors", "count");
		if ((uidlOk != null && uidlOk < 1) || (appErrors != null && appErrors > 0)) {
			out.add(new Finding("vaadin-protocol-errors", Severity.CRITICAL, "vaadin",
					"Vaadin reported protocol or application errors under load",
					ev("uidlOkRate", uidlOk, "appErrors", appErrors), "UIDL ok rate < 100% or application errors > 0",
					"Look for session expiry, sync-id mismatches or server exceptions in the application log at the "
							+ "times of the errors."));
		}
	}

	private static void outcome(MetricIndex m, String key, String id, String kind, List<Finding> out) {
		Double rate = m.run(key, "rate");
		if (rate != null && rate < 1) {
			Severity s = rate < OUTCOME_CRITICAL ? Severity.CRITICAL : Severity.WARNING;
			out.add(new Finding(id, s, "errors", "Only " + pct(rate) + " of " + kind
					+ " iterations verified their business outcome", ev(key + "Rate", rate, "iterations",
							m.run(key, "count")), "< 100% (critical < " + pct(OUTCOME_CRITICAL) + ")",
					"A failed business outcome means the user journey did not complete; treat its latency figures as "
							+ "unreliable until fixed."));
		}
	}

	private static void latency(MetricIndex m, List<Finding> out) {
		Double p95 = m.run("vaadin_uidl_duration", "p95");
		if (p95 != null && p95 > UIDL_P95_WARN_MS) {
			out.add(new Finding("slow-uidl", Severity.WARNING, "latency", "Vaadin UIDL p95 is " + fmt(p95) + " ms",
					ev("uidlP95Ms", p95, "uidlP99Ms", m.run("vaadin_uidl_duration", "p99")),
					"> " + fmt(UIDL_P95_WARN_MS) + " ms",
					"Correlate with the server findings below (GC, SQL, connections) to locate where the time goes."));
		}
		Map<String, Object> tenantP95 = new LinkedHashMap<>();
		double min = Double.MAX_VALUE;
		double max = 0;
		String metric = m.tenants().stream()
				.allMatch(t -> m.get("vaadin_uidl_duration", MetricIndex.tenantScope(t), "p95") != null)
						? "vaadin_uidl_duration" : "http_req_duration";
		for (String t : m.tenants()) {
			Double v = m.get(metric, MetricIndex.tenantScope(t), "p95");
			if (v != null) {
				tenantP95.put(t, round(v));
				min = Math.min(min, v);
				max = Math.max(max, v);
			}
		}
		if (tenantP95.size() >= 2 && min > 0 && max / min > TENANT_P95_SPREAD && max - min > TENANT_P95_SPREAD_MIN_MS) {
			out.add(new Finding("tenant-latency-spread", Severity.WARNING, "tenancy",
					"Tenants experienced markedly different response times (" + metric + " p95 " + fmt(min) + " to "
							+ fmt(max) + " ms)",
					ev("metric", metric, "p95ByTenantMs", tenantP95), "max/min tenant p95 > " + TENANT_P95_SPREAD
							+ " and > " + fmt(TENANT_P95_SPREAD_MIN_MS) + " ms apart",
					"Compare the tenants' data volumes and queries (missing tenant_id indexes, per-tenant caches); "
							+ "if a busy tenant slows the others, look for shared locks, pool exhaustion or "
							+ "per-tenant rate limits."));
		}
	}

	/**
	 * Client-measured UIDL time far above the server's own processing time means the difference is spent outside the
	 * application code (network, servlet container queueing, or a saturated load generator).
	 */
	private static void timing(MetricIndex m, EvidenceDelta e, List<Finding> out) {
		Double client = m.run("vaadin_uidl_duration", "avg");
		Double millis = e.delta("vaadin.requestMillis.uidl");
		Double count = e.delta("vaadin.requests.uidl");
		if (client == null || millis == null || count == null || count <= 0) {
			return;
		}
		double server = millis / count;
		if (client - server > CLIENT_SERVER_GAP_MS && client > server * CLIENT_SERVER_RATIO) {
			out.add(new Finding("client-server-gap", Severity.WARNING, "latency",
					"Clients measured " + fmt(client) + " ms per UIDL request on average, the server spent "
							+ fmt(server) + " ms",
					ev("clientUidlAvgMs", client, "serverUidlMeanMs", server, "serverUidlRequests", count),
					"client avg > " + CLIENT_SERVER_RATIO + " x server mean and > " + fmt(CLIENT_SERVER_GAP_MS)
							+ " ms apart",
					"Check load generator saturation, the network path and the servlet container's thread pool and "
							+ "accept queue; the application code itself is not where the time goes."));
		}
	}

	/**
	 * Application consistency checks: any evidence section may publish {@code invariants}, a map of check name to the
	 * current number of violations (e.g. lost stock updates, rows visible across tenants). Violations are absolute
	 * counts, not deltas: a non-zero value is a defect whether or not this run caused it.
	 */
	private static void invariants(EvidenceDelta e, List<Finding> out) {
		Map<String, Object> violated = new LinkedHashMap<>();
		e.invariants().forEach((name, count) -> {
			if (count > 0) {
				Double before = e.before(name.replace("/", ".invariants."));
				violated.put(name, before == null ? ev("violations", count.longValue())
						: ev("violations", count.longValue(), "before", before.longValue()));
			}
		});
		if (!violated.isEmpty()) {
			out.add(new Finding("invariant-violations", Severity.CRITICAL, "data-integrity",
					violated.size() + " application consistency check(s) failed", violated, "violations > 0",
					"Load exposed lost updates, missing locking or isolation leaks. Find the affected rows with the "
							+ "check's query, fix the concurrency defect and re-run before trusting any capacity figure."));
		}
	}

	private static void services(EvidenceDelta e, List<Finding> out) {
		List<EvidenceDelta.ServiceDelta> failed = e.services().stream().filter(s -> s.errors() > 0).toList();
		if (!failed.isEmpty()) {
			Map<String, Object> ev = new LinkedHashMap<>();
			failed.forEach(s -> ev.put(s.operation(), Map.of("calls", s.calls(), "errors", s.errors())));
			out.add(new Finding("service-errors", Severity.WARNING, "errors",
					failed.size() + " business operation(s) threw exceptions under load", ev, "errors > 0",
					"Find the exceptions in the application log; expected outcomes such as optimistic-lock conflicts "
							+ "are fine if the scenario handles them, anything else is a defect under load."));
		}
	}

	private static void jvm(ReportData data, EvidenceDelta e, List<Finding> out) {
		Duration d = data.measuredDuration();
		Double gc = e.delta("jvm.gcTimeMillis");
		if (gc != null && d != null && !d.isZero()) {
			double ratio = gc / d.toMillis();
			if (ratio > GC_OVERHEAD_WARN) {
				out.add(new Finding("gc-overhead", ratio > GC_OVERHEAD_CRITICAL ? Severity.CRITICAL : Severity.WARNING,
						"jvm", "Garbage collection took " + pct(ratio) + " of the run's wall-clock time",
						ev("gcTimeMillis", gc, "gcCollections", e.delta("jvm.gcCollections"), "intervalMillis",
								d.toMillis()),
						"> " + pct(GC_OVERHEAD_WARN) + " (critical > " + pct(GC_OVERHEAD_CRITICAL) + ")",
						"Increase the heap or reduce per-session allocations; check the session memory figures below."));
			}
		}
		Double heapMax = e.after("jvm.heapMaxBytes");
		Double postGc = e.after("sessionMemory.lastPostGcHeapBytes");
		if (heapMax != null && heapMax > 0 && postGc != null && postGc / heapMax > HEAP_POST_GC_WARN) {
			out.add(new Finding("heap-pressure", Severity.WARNING, "jvm",
					"Live heap after GC is " + pct(postGc / heapMax) + " of the maximum heap",
					ev("postGcHeapBytes", postGc, "heapMaxBytes", heapMax), "> " + pct(HEAP_POST_GC_WARN),
					"The application is close to its heap limit; raise -Xmx or reduce retained session state."));
		}
	}

	private static void vaadin(ReportData data, EvidenceDelta e, ReportOptions options, List<Finding> out) {
		Double perSession = e.after("sessionMemory.heapPerSessionEstimateBytes");
		Double heapMax = e.after("jvm.heapMaxBytes");
		Double idle = e.after("sessionMemory.idlePostGcHeapBytes");
		if (perSession != null && perSession > 0 && heapMax != null && heapMax > 0) {
			double projected = (idle == null ? 0 : idle) + perSession * options.targetUsers();
			double ratio = projected / heapMax;
			boolean warn = ratio > HEAP_PROJECTION_WARN;
			out.add(new Finding("session-memory-projection", warn ? Severity.WARNING : Severity.INFO, "vaadin",
					"At the measured " + bytes(perSession) + " heap per session, " + options.targetUsers()
							+ " concurrent users need about " + bytes(projected) + " (" + pct(ratio) + " of max heap)",
					ev("heapPerSessionBytes", perSession, "idlePostGcHeapBytes", idle, "targetUsers",
							options.targetUsers(), "projectedHeapBytes", projected, "heapMaxBytes", heapMax),
					"projected live heap > " + pct(HEAP_PROJECTION_WARN) + " of max heap",
					warn ? "Size -Xmx for the projection with headroom, scale out with sticky sessions, or reduce "
							+ "server-side UI state per session." : null));
		}
		Double uiState = e.after("sessionMemory.serializedMeanBytes");
		if (uiState != null && uiState > UI_STATE_MEAN_WARN_BYTES) {
			out.add(new Finding("ui-state-large", Severity.WARNING, "vaadin",
					"Mean serialized session state is " + bytes(uiState),
					ev("serializedMeanBytes", uiState, "serializedMaxBytes",
							e.after("sessionMemory.serializedMaxBytes")),
					"> " + bytes(UI_STATE_MEAN_WARN_BYTES),
					"Look for large component trees, eagerly loaded Grid items or caches held in UI or session scope."));
		}
		Double active = e.after("vaadin.sessionsActive");
		int peak = data.run().peakVus();
		if (active != null && peak > 0 && active > RETAINED_SESSIONS_FACTOR * peak) {
			Map<String, Object> ev = ev("sessionsActiveAfter", active, "peakVus", peak, "sessionsCreated",
					e.delta("vaadin.sessionsCreated"), "sessionsDestroyed", e.delta("vaadin.sessionsDestroyed"),
					"sessionLifetimeMeanSeconds", e.after("vaadin.sessionLifetimeMeanSeconds"));
			if (perSession != null) {
				ev.put("retainedHeapEstimateBytes", active * perSession);
			}
			out.add(new Finding("retained-sessions", Severity.WARNING, "vaadin",
					fmt(active) + " sessions were still active after the run, " + fmt(active / peak)
							+ "x the peak virtual users",
					ev, "active sessions > " + fmt(RETAINED_SESSIONS_FACTOR) + "x peak virtual users",
					"Sessions are held until their timeout; make journeys log out or review the session timeout, "
							+ "since every idle session keeps its UI state in memory."));
		}
	}

	private static void database(EvidenceDelta e, List<Finding> out) {
		Double total = e.after("database.connectionsTotal");
		Double max = e.after("database.connectionsMax");
		if (total != null && max != null && max > 0 && total / max > DB_CONNECTIONS_WARN) {
			out.add(new Finding("db-connections", Severity.WARNING, "database",
					"PostgreSQL connections at " + pct(total / max) + " of max_connections",
					ev("connectionsTotal", total, "connectionsMax", max, "connectionsActive",
							e.after("database.connectionsActive")),
					"> " + pct(DB_CONNECTIONS_WARN), "Reduce pool sizes across application instances or put a "
							+ "connection pooler (e.g. PgBouncer) in front of PostgreSQL."));
		}
		Double deadlocks = e.delta("database.deadlocks");
		if (deadlocks != null && deadlocks > 0) {
			out.add(new Finding("deadlocks", Severity.CRITICAL, "database", fmt(deadlocks)
					+ " deadlocks during the run", ev("deadlocks", deadlocks), "> 0",
					"Make concurrent transactions lock rows in a consistent order; the PostgreSQL log names the "
							+ "statements involved."));
		}
		Double waits = e.after("database.lockWaits");
		if (waits != null && waits > 0) {
			out.add(new Finding("lock-waits", Severity.WARNING, "database", fmt(waits)
					+ " connections were waiting for a lock when the run ended", ev("lockWaits", waits),
					"> 0 at the after snapshot",
					"Look for long transactions or hot rows updated by many users; see pg_locks during a re-run."));
		}
		Double temp = e.delta("database.tempBytes");
		if (temp != null && temp > 0) {
			out.add(new Finding("temp-spill", Severity.WARNING, "database", "Queries spilled " + bytes(temp)
					+ " to temporary files", ev("tempBytes", temp), "> 0",
					"Sorts or hashes exceed work_mem; check the slowest statements' plans or raise work_mem."));
		}
		Double hit = e.delta("database.blocksHit");
		Double read = e.delta("database.blocksRead");
		if (hit != null && read != null && hit + read > CACHE_MIN_BLOCKS) {
			double ratio = hit / (hit + read);
			if (ratio < CACHE_HIT_MIN) {
				out.add(new Finding("cache-hit", Severity.WARNING, "database", "Buffer cache hit ratio "
						+ pct(ratio) + " during the run", ev("blocksHit", hit, "blocksRead", read),
						"< " + pct(CACHE_HIT_MIN) + " over > " + fmt(CACHE_MIN_BLOCKS) + " blocks",
						"The working set does not fit shared_buffers; add memory or reduce the data each query reads."));
			}
		}
		Double commits = e.delta("database.transactionsCommitted");
		Double rollbacks = e.delta("database.transactionsRolledBack");
		if (commits != null && rollbacks != null && commits + rollbacks > 0
				&& rollbacks / (commits + rollbacks) > ROLLBACK_WARN) {
			out.add(new Finding("rollbacks", Severity.WARNING, "database", pct(rollbacks / (commits + rollbacks))
					+ " of transactions rolled back", ev("rolledBack", rollbacks, "committed", commits),
					"> " + pct(ROLLBACK_WARN), "Rollbacks under load usually mean constraint or optimistic-locking "
							+ "conflicts; check the application log."));
		}
		List<StatementDelta> statements = e.statements();
		double sum = statements.stream().mapToDouble(StatementDelta::totalMillis).sum();
		for (StatementDelta s : statements) {
			if (s.meanMillis() > SLOW_SQL_MEAN_MS && s.calls() >= 10) {
				out.add(new Finding("slow-sql", Severity.WARNING, "database",
						"Statement averaged " + fmt(s.meanMillis()) + " ms over " + s.calls() + " calls",
						statementEvidence(s, sum), "mean > " + fmt(SLOW_SQL_MEAN_MS) + " ms (at least 10 calls)",
						"Run EXPLAIN (ANALYZE, BUFFERS) on this statement with representative parameters and add or "
								+ "adjust indexes."));
			}
		}
		if (!statements.isEmpty() && sum > 0) {
			StatementDelta top = statements.get(0);
			double share = top.totalMillis() / sum;
			if (share > DOMINANT_SQL_SHARE && top.calls() >= DOMINANT_SQL_MIN_CALLS
					&& top.meanMillis() <= SLOW_SQL_MEAN_MS) {
				out.add(new Finding("dominant-sql", Severity.INFO, "database",
						"One statement accounts for " + pct(share) + " of tracked database time",
						statementEvidence(top, sum), "> " + pct(DOMINANT_SQL_SHARE) + " of tracked time and >= "
								+ DOMINANT_SQL_MIN_CALLS + " calls",
						"This statement is the first place to optimise (plan, indexes, caching or fewer calls per "
								+ "user action)."));
			}
		}
	}

	private static Map<String, Object> statementEvidence(StatementDelta s, double sum) {
		Map<String, Object> ev = ev("statement", s.statement(), "calls", s.calls(), "meanMillis", s.meanMillis(),
				"totalMillis", s.totalMillis(), "rows", s.rows(), "shareOfTrackedTime",
				sum > 0 ? s.totalMillis() / sum : null);
		if (s.beforeUnknown()) {
			ev.put("note", "not in the before snapshot's top statements; counts include activity before the run");
		}
		return ev;
	}

	private static void browser(MetricIndex m, List<Finding> out) {
		Double lcp = m.run("browser_lcp", "p95");
		if (lcp != null && lcp > LCP_P95_WARN_MS) {
			out.add(new Finding("browser-lcp", Severity.WARNING, "browser", "Largest Contentful Paint p95 is "
					+ fmt(lcp) + " ms", ev("lcpP95Ms", lcp, "lcpMedMs", m.run("browser_lcp", "med")),
					"> " + fmt(LCP_P95_WARN_MS) + " ms (Core Web Vitals 'good' limit)",
					"Compare with browser_navigation_ttfb: a high TTFB points at the server, a low TTFB at bundle size "
							+ "or rendering."));
		}
		Double pageErrors = m.run("browser_page_errors", "count");
		Double consoleErrors = m.run("browser_console_errors", "count");
		if ((pageErrors != null && pageErrors > 0) || (consoleErrors != null && consoleErrors > 0)) {
			out.add(new Finding("browser-errors", Severity.WARNING, "browser", "Browsers logged JavaScript errors",
					ev("pageErrors", pageErrors, "consoleErrors", consoleErrors), "> 0",
					"Reproduce one journey with the browser devtools open; client errors under load are often "
							+ "timeouts or lost server state."));
		}
	}

	// ------------------------------------------------------------------ helpers

	static Map<String, Object> ev(Object... kv) {
		Map<String, Object> map = new LinkedHashMap<>();
		for (int i = 0; i < kv.length; i += 2) {
			Object v = kv[i + 1];
			if (v != null) {
				map.put((String) kv[i], v instanceof Double d ? round(d) : v);
			}
		}
		return map;
	}

	static double round(double v) {
		if (Math.abs(v) >= 100) {
			return Math.round(v * 10) / 10.0;
		}
		return Math.round(v * 10_000) / 10_000.0;
	}

	static String fmt(double v) {
		if (v == Math.rint(v) && Math.abs(v) < 1e15) {
			return String.format(Locale.ROOT, "%,d", (long) v);
		}
		return String.format(Locale.ROOT, Math.abs(v) >= 100 ? "%,.0f" : "%.2f", v);
	}

	static String pct(double ratio) {
		return String.format(Locale.ROOT, ratio < 0.01 ? "%.2f%%" : "%.1f%%", ratio * 100);
	}

	static String bytes(double b) {
		String[] units = { "B", "KiB", "MiB", "GiB", "TiB" };
		int i = 0;
		while (Math.abs(b) >= 1024 && i < units.length - 1) {
			b /= 1024;
			i++;
		}
		return String.format(Locale.ROOT, i == 0 ? "%.0f %s" : "%.1f %s", b, units[i]);
	}

	private static Boolean bool(JsonNode n) {
		return n == null ? null : n.asBoolean(false);
	}
}
