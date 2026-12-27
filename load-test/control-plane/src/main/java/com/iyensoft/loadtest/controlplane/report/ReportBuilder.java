package com.iyensoft.loadtest.controlplane.report;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.iyensoft.loadtest.controlplane.domain.MetricDefinition;
import com.iyensoft.loadtest.controlplane.domain.RunWorker;
import com.iyensoft.loadtest.controlplane.report.EvidenceDelta.StatementDelta;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Builds the canonical JSON run report (spec section 14). The HTML report is rendered from this document, so both
 * always show the same numbers. Values that were not measured are omitted rather than reported as zero.
 */
public final class ReportBuilder {

	public static final int FORMAT_VERSION = 1;
	public static final int TOP_STATEMENTS = 10;

	/** Evidence sections summarised by the report; any other section is copied verbatim under server.custom. */
	private static final Set<String> KNOWN_SECTIONS = Set.of("jvm", "vaadin", "database", "sessionMemory",
			"services", "capturedAt");
	private static final List<String> STATS = List.of("count", "avg", "min", "med", "p90", "p95", "p99", "max");

	private final JsonMapper json;

	public ReportBuilder(JsonMapper json) {
		this.json = json;
	}

	/**
	 * @param baseline the run to compare against, or {@code null} for no comparison
	 */
	public ObjectNode build(ReportData data, ReportData baseline, ReportOptions options, Instant generatedAt) {
		ObjectNode root = json.createObjectNode();
		root.put("formatVersion", FORMAT_VERSION);
		root.put("generatedAt", generatedAt.toString());
		root.put("provisional", !data.run().status().terminal());
		root.put("targetUsers", options.targetUsers());
		run(root.putObject("run"), data);
		JsonNode cfg = data.configuration() == null ? json.createObjectNode() : data.configuration();
		ObjectNode app = root.putObject("application");
		copy(app, "key", cfg.at("/application/key"));
		copy(app, "name", cfg.at("/application/name"));
		ObjectNode env = root.putObject("environment");
		for (String f : List.of("key", "name", "kind", "baseUrl")) {
			copy(env, f, cfg.at("/environment/" + f));
		}
		load(root.putObject("load"), cfg);
		MetricIndex m = data.index();
		throughput(root.putObject("throughput"), m);
		latency(root.putArray("latency"), data, m);
		errors(root.putObject("errors"), m);
		tenantResults(root.putArray("tenantResults"), cfg, m);
		workers(root.putArray("workers"), data, m);
		server(root.putObject("server"), data);
		List<Finding> findings = BottleneckAnalyzer.analyze(data, options);
		ArrayNode fa = root.putArray("findings");
		ArrayNode recommendations = root.putArray("recommendations");
		for (Finding f : findings) {
			ObjectNode n = fa.addObject();
			n.put("id", f.id()).put("severity", f.severity().value()).put("category", f.category())
					.put("title", f.title()).put("threshold", f.threshold());
			n.set("evidence", json.valueToTree(f.evidence()));
			if (f.recommendation() != null) {
				n.put("recommendation", f.recommendation());
				recommendations.addObject().put("findingId", f.id()).put("severity", f.severity().value())
						.put("text", f.recommendation());
			}
		}
		ArrayNode na = root.putArray("notAssessed");
		BottleneckAnalyzer.notAssessed(data).forEach(na::add);
		if (baseline != null) {
			comparison(root.putObject("comparison"), RunComparison.compare(data, baseline, options));
		} else {
			root.putNull("comparison");
		}
		return root;
	}

	private void run(ObjectNode n, ReportData data) {
		var r = data.run();
		n.put("id", r.id().toString()).put("runNumber", r.runNumber()).put("label", r.label())
				.put("status", r.status().value()).put("statusReason", r.statusReason())
				.put("requestedBy", r.requestedBy());
		putTime(n, "createdAt", r.createdAt());
		putTime(n, "startedAt", r.startedAt());
		putTime(n, "finishedAt", r.finishedAt());
		if (r.startedAt() != null && r.finishedAt() != null) {
			n.put("elapsedSeconds", Duration.between(r.startedAt(), r.finishedAt()).toMillis() / 1000.0);
		}
	}

	private void load(ObjectNode n, JsonNode cfg) {
		JsonNode w = cfg.path("workload");
		copy(n, "profileKey", w.path("profileKey"));
		copy(n, "profileKind", w.path("kind"));
		copy(n, "executor", w.path("executor"));
		int peak = w.path("peakVus").asInt(0);
		int browser = w.path("browserUsers").asInt(0);
		boolean protocol = false;
		for (JsonNode s : cfg.path("scenarios")) {
			protocol |= !"playwright".equals(s.path("engine").asString());
		}
		// peakVus sizes the k6 scenarios and browserUsers the Playwright ones; the two populations are independent.
		int protocolUsers = protocol ? peak : 0;
		n.put("peakVus", peak);
		n.put("protocolUsers", protocolUsers);
		n.put("browserUsers", browser);
		n.put("concurrentUsers", protocolUsers + browser);
		copy(n, "durationSeconds", w.path("durationSeconds"));
		// The workload definition carries the ramp (stages), think time and thresholds; it holds no secrets.
		copy(n, "definition", w.path("definition"));
		ArrayNode tenants = n.putArray("tenants");
		long totalUsers = 0;
		for (JsonNode t : cfg.at("/environment/tenants")) {
			totalUsers += t.path("userCount").asLong();
		}
		for (JsonNode t : cfg.at("/environment/tenants")) {
			ObjectNode o = tenants.addObject();
			copy(o, "key", t.path("key"));
			copy(o, "name", t.path("name"));
			o.put("userCount", t.path("userCount").asLong());
			if (totalUsers > 0) {
				o.put("share", t.path("userCount").asLong() / (double) totalUsers);
			}
		}
		ArrayNode scenarios = n.putArray("scenarios");
		long totalWeight = 0;
		for (JsonNode s : cfg.path("scenarios")) {
			totalWeight += s.path("weight").asLong(1);
		}
		for (JsonNode s : cfg.path("scenarios")) {
			ObjectNode o = scenarios.addObject();
			for (String f : List.of("key", "version", "engine", "weight", "modifiesData")) {
				copy(o, f, s.path(f));
			}
			if (totalWeight > 0) {
				o.put("share", s.path("weight").asLong(1) / (double) totalWeight);
			}
		}
	}

	private static void throughput(ObjectNode n, MetricIndex m) {
		put(n, "requests", m.run("http_reqs", "count"));
		put(n, "requestsPerSecond", m.run("http_reqs", "rate"));
		put(n, "iterations", m.run("iterations", "count"));
		put(n, "iterationsPerSecond", m.run("iterations", "rate"));
		put(n, "uidlRequests", m.run("vaadin_uidl_duration", "count"));
		put(n, "uiInits", m.run("vaadin_ui_inits", "count"));
		put(n, "logins", m.run("vaadin_logins", "count"));
		put(n, "browserIterations", m.run("browser_iterations", "count"));
		put(n, "droppedIterations", m.run("dropped_iterations", "count"));
	}

	private void latency(ArrayNode out, ReportData data, MetricIndex m) {
		List<String> scopes = new ArrayList<>();
		scopes.add(MetricIndex.RUN);
		scopes.addAll(m.stepScopes(MetricIndex.RUN));
		for (MetricDefinition d : data.definitions().values().stream()
				.filter(d -> "trend".equals(d.kind())).sorted((a, b) -> a.key().compareTo(b.key())).toList()) {
			for (String scope : scopes) {
				if (m.get(d.key(), scope, "p95") == null && m.get(d.key(), scope, "avg") == null) {
					continue;
				}
				ObjectNode o = out.addObject();
				o.put("metric", d.key()).put("scope", scope).put("unit", d.unit()).put("description", d.description());
				for (String stat : STATS) {
					put(o, stat, m.get(d.key(), scope, stat));
				}
			}
		}
	}

	private static void errors(ObjectNode n, MetricIndex m) {
		put(n, "httpReqFailedRate", m.run("http_req_failed", "rate"));
		put(n, "checksRate", m.run("checks", "rate"));
		put(n, "businessOutcomeRate", m.run("business_outcome_ok", "rate"));
		put(n, "uidlOkRate", m.run("vaadin_uidl_ok", "rate"));
		put(n, "vaadinAppErrors", m.run("vaadin_app_errors", "count"));
		put(n, "browserWorkflowOkRate", m.run("browser_workflow_ok", "rate"));
		put(n, "browserPageErrors", m.run("browser_page_errors", "count"));
		put(n, "browserConsoleErrors", m.run("browser_console_errors", "count"));
		put(n, "browserFailedRequests", m.run("browser_failed_requests", "count"));
	}

	/**
	 * Per-tenant results of a run whose profile split the load by {@code tenantDistribution}: the share of load each
	 * tenant was given and what its users experienced, so one tenant's load can be told apart from another's.
	 */
	private static void tenantResults(ArrayNode out, JsonNode cfg, MetricIndex m) {
		JsonNode distribution = cfg.at("/workload/definition/tenantDistribution");
		for (String tenant : m.tenants()) {
			String scope = MetricIndex.tenantScope(tenant);
			ObjectNode o = out.addObject().put("tenant", tenant);
			if (distribution.path(tenant).isNumber()) {
				o.put("loadPercent", distribution.path(tenant).asInt());
			}
			put(o, "iterations", m.get("iterations", scope, "count"));
			put(o, "requests", m.get("http_reqs", scope, "count"));
			put(o, "requestP95Ms", m.get("http_req_duration", scope, "p95"));
			put(o, "requestAvgMs", m.get("http_req_duration", scope, "avg"));
			put(o, "uidlRequests", m.get("vaadin_uidl_duration", scope, "count"));
			put(o, "uidlP95Ms", m.get("vaadin_uidl_duration", scope, "p95"));
			put(o, "iterationP95Ms", m.get("iteration_duration", scope, "p95"));
			put(o, "httpReqFailedRate", m.get("http_req_failed", scope, "rate"));
			put(o, "checksRate", m.get("checks", scope, "rate"));
			put(o, "businessOutcomeRate", m.get("business_outcome_ok", scope, "rate"));
			put(o, "vaadinAppErrors", m.get("vaadin_app_errors", scope, "count"));
		}
	}

	private void workers(ArrayNode out, ReportData data, MetricIndex m) {
		for (RunWorker w : data.workers()) {
			ObjectNode o = out.addObject();
			o.put("name", w.workerName()).put("kind", w.kind().value()).put("assignedVus", w.assignedVus())
					.put("status", w.status().value());
			String scope = MetricIndex.WORKER_PREFIX + w.workerName();
			put(o, "requests", m.get("http_reqs", scope, "count"));
			put(o, "p95Ms", m.get("http_req_duration", scope, "p95"));
			put(o, "browserIterations", m.get("browser_iterations", scope, "count"));
			JsonNode h = w.health() == null ? json.createObjectNode() : w.health();
			for (String f : List.of("executionSegment", "readyWaitMillis", "startLateMillis", "thresholdsPassed",
					"exitCode", "durationSeconds", "reason")) {
				copy(o, f, h.path(f));
			}
			copy(o, "capacity", h.path("capacity"));
		}
	}

	private void server(ObjectNode n, ReportData data) {
		EvidenceDelta e = data.evidence();
		n.put("evidenceBefore", e.hasBoth());
		n.put("evidenceAfter", e.hasAfter());
		if (!e.hasAfter()) {
			return;
		}
		Duration d = data.measuredDuration();
		if (d != null) {
			n.put("intervalSeconds", d.toMillis() / 1000.0);
		}
		ObjectNode jvm = n.putObject("jvm");
		for (String f : List.of("heapUsedBytes", "heapCommittedBytes", "heapMaxBytes", "liveThreads", "peakThreads",
				"availableProcessors")) {
			put(jvm, f, e.after("jvm." + f));
		}
		put(jvm, "gcTimeMillis", e.delta("jvm.gcTimeMillis"));
		put(jvm, "gcCollections", e.delta("jvm.gcCollections"));
		put(jvm, "gcOverhead", RunComparison.gcOverhead(data));

		ObjectNode vaadin = n.putObject("vaadin");
		put(vaadin, "sessionsActive", e.after("vaadin.sessionsActive"));
		put(vaadin, "uisActive", e.after("vaadin.uisActive"));
		put(vaadin, "sessionsCreated", e.delta("vaadin.sessionsCreated"));
		put(vaadin, "sessionsDestroyed", e.delta("vaadin.sessionsDestroyed"));
		put(vaadin, "uisCreated", e.delta("vaadin.uisCreated"));
		put(vaadin, "sessionLifetimeMeanSeconds", e.after("vaadin.sessionLifetimeMeanSeconds"));
		for (String r : List.of("init", "uidl", "other")) {
			put(vaadin, "requests" + Character.toUpperCase(r.charAt(0)) + r.substring(1),
					e.delta("vaadin.requests." + r));
		}
		put(vaadin, "requestsHeartbeat", e.delta("vaadin.requests.heartbeat"));
		// Server-side processing time per request (interceptor start to end), to cross-check client-side timings.
		for (String r : List.of("init", "uidl")) {
			Double millis = e.delta("vaadin.requestMillis." + r);
			Double count = e.delta("vaadin.requests." + r);
			if (millis != null && count != null && count > 0) {
				vaadin.put("server" + Character.toUpperCase(r.charAt(0)) + r.substring(1) + "MeanMillis",
						millis / count);
			}
		}

		ObjectNode memory = n.putObject("sessionMemory");
		for (String f : List.of("heapPerSessionEstimateBytes", "serializedMeanBytes", "serializedMaxBytes",
				"idlePostGcHeapBytes", "lastPostGcHeapBytes", "serializedSamples", "componentCountSamples",
				"componentCountMean", "componentCountMax")) {
			put(memory, f, e.after("sessionMemory." + f));
		}
		copy(memory, "method", e.afterNode("sessionMemory.method"));

		database(n.putObject("database"), e, d);
		services(n, e);

		ObjectNode custom = n.putObject("custom");
		JsonNode after = data.evidenceAfter();
		for (Map.Entry<String, JsonNode> section : after.properties()) {
			if (!KNOWN_SECTIONS.contains(section.getKey())) {
				custom.set(section.getKey(), section.getValue());
			}
		}
	}

	/** Business operations executed during the run, from the starter's {@code services} evidence. */
	private static void services(ObjectNode n, EvidenceDelta e) {
		if (e.afterNode("services") == null) {
			return;
		}
		ObjectNode services = n.putObject("services");
		List<EvidenceDelta.ServiceDelta> deltas = e.services();
		services.put("calls", deltas.stream().mapToLong(EvidenceDelta.ServiceDelta::calls).sum());
		services.put("errors", deltas.stream().mapToLong(EvidenceDelta.ServiceDelta::errors).sum());
		ArrayNode operations = services.putArray("operations");
		for (EvidenceDelta.ServiceDelta s : deltas) {
			operations.addObject().put("operation", s.operation()).put("calls", s.calls()).put("errors", s.errors())
					.put("totalMillis", s.totalMillis()).put("meanMillis", s.meanMillis());
		}
	}

	private static void database(ObjectNode db, EvidenceDelta e, Duration d) {
		if (e.afterNode("database") == null) {
			return;
		}
		copy(db, "system", e.afterNode("database.system"));
		copy(db, "error", e.afterNode("database.error"));
		for (String f : List.of("connectionsTotal", "connectionsMax", "connectionsActive", "connectionsIdle",
				"connectionsIdleInTransaction", "lockWaits")) {
			put(db, f, e.after("database." + f));
		}
		for (String f : List.of("transactionsCommitted", "transactionsRolledBack", "deadlocks", "tempBytes",
				"rowsFetched", "rowsInserted", "rowsUpdated", "rowsDeleted")) {
			put(db, f, e.delta("database." + f));
		}
		Double commits = e.delta("database.transactionsCommitted");
		if (commits != null && d != null && !d.isZero()) {
			db.put("transactionsPerSecond", commits / (d.toMillis() / 1000.0));
		}
		Double hit = e.delta("database.blocksHit");
		Double read = e.delta("database.blocksRead");
		if (hit != null && read != null && hit + read > 0) {
			db.put("cacheHitRatio", hit / (hit + read));
		} else {
			put(db, "cacheHitRatio", e.after("database.cacheHitRatio"));
		}
		copy(db, "statementsAvailable", e.afterNode("database.statementsAvailable"));
		List<StatementDelta> statements = e.statements();
		double total = statements.stream().mapToDouble(StatementDelta::totalMillis).sum();
		if (!statements.isEmpty()) {
			db.put("trackedStatementMillis", total);
		}
		ArrayNode top = db.putArray("topStatements");
		for (StatementDelta s : statements.subList(0, Math.min(TOP_STATEMENTS, statements.size()))) {
			ObjectNode o = top.addObject();
			o.put("id", s.id()).put("statement", s.statement()).put("calls", s.calls())
					.put("totalMillis", s.totalMillis()).put("meanMillis", s.meanMillis()).put("rows", s.rows())
					.put("share", total > 0 ? s.totalMillis() / total : 0).put("beforeUnknown", s.beforeUnknown());
			put(o, "maxMillisSinceReset", s.maxMillisSinceReset());
		}
	}

	private void comparison(ObjectNode n, RunComparison.Result r) {
		ObjectNode b = n.putObject("baseline");
		b.put("runId", r.baseline().runId()).put("runNumber", r.baseline().runNumber())
				.put("label", r.baseline().label()).put("status", r.baseline().status())
				.put("finishedAt", r.baseline().finishedAt());
		n.put("comparable", r.comparable());
		ArrayNode diffs = n.putArray("differences");
		r.differences().forEach(diffs::add);
		n.put("regressions", r.regressions());
		n.put("improvements", r.improvements());
		ArrayNode rows = n.putArray("rows");
		for (RunComparison.Row row : r.rows()) {
			ObjectNode o = rows.addObject();
			o.put("metric", row.metric()).put("stat", row.stat()).put("unit", row.unit())
					.put("higherIsBetter", row.higherIsBetter()).put("baseline", row.baseline())
					.put("current", row.current()).put("verdict", row.verdict().value())
					.put("regression", row.regression());
			put(o, "change", row.change());
		}
	}

	// ------------------------------------------------------------------ helpers

	private static void put(ObjectNode n, String field, Double value) {
		if (value != null && Double.isFinite(value)) {
			n.put(field, value);
		}
	}

	private static void copy(ObjectNode n, String field, JsonNode value) {
		if (value != null && !value.isMissingNode() && !value.isNull()) {
			n.set(field, value.deepCopy());
		}
	}

	private static void putTime(ObjectNode n, String field, Instant t) {
		if (t != null) {
			n.put(field, t.toString());
		}
	}
}
