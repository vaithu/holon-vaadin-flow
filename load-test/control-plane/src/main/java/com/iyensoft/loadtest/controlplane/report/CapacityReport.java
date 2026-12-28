package com.iyensoft.loadtest.controlplane.report;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Final capacity report (spec sections 15 and 16, phase 9) built from the stored reports of finished runs.
 * <p>
 * Every run is checked against the ten section 15 criteria. Each check is {@code pass}, {@code fail} or
 * {@code not_measured} and cites the measured values it used; a missing value is never treated as a pass. Runs of
 * workload kind smoke, load or custom are placed on the progressive stage at or below their peak concurrent users; the
 * newest run on a stage decides it. The verified capacity is the highest stage that, together with every lower stage,
 * passed all checks. Stages without a run are reported as not run, never extrapolated.
 */
public final class CapacityReport {

	public static final int FORMAT_VERSION = 1;
	public static final List<Integer> DEFAULT_STAGES = List.of(100, 500, 1000, 2500, 5000, 10000);
	public static final double SUCCESS_RATE_MIN = 0.99;
	public static final double ERROR_RATE_MAX = 0.01;
	public static final double SERVER_COVERAGE_MIN = 0.99;
	/** The client cannot be faster than the server's own processing; allow this much timer and sampling noise. */
	public static final double CLIENT_SERVER_FLOOR = 0.9;

	private static final Set<String> STAGE_KINDS = Set.of("smoke", "load", "custom");

	public enum Status {
		PASS, FAIL, NOT_MEASURED;

		public String value() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public record Check(String id, String title, Status status, String criterion, Map<String, Object> evidence) {
	}

	/**
	 * @param stages     concurrent-user stages to report
	 * @param sharedHost whether load generators shared a host with the application under test
	 */
	public record Options(List<Integer> stages, boolean sharedHost) {
	}

	private final JsonMapper json;

	public CapacityReport(JsonMapper json) {
		this.json = json;
	}

	/**
	 * @param runReports      reports of the runs to assess, as built by {@link ReportBuilder}
	 * @param negativeControl report of a run deliberately set up to fail (e.g. a wrong password), or {@code null}
	 */
	public ObjectNode build(List<JsonNode> runReports, JsonNode negativeControl, Options options,
			Instant generatedAt) {
		List<Integer> stages = options.stages().stream().distinct().sorted().toList();
		ObjectNode root = json.createObjectNode();
		root.put("formatVersion", FORMAT_VERSION);
		root.put("generatedAt", generatedAt.toString());
		root.put("sharedHost", options.sharedHost());
		ArrayNode requested = root.putArray("stagesRequested");
		stages.forEach(requested::add);

		List<JsonNode> sorted = new ArrayList<>(runReports);
		sorted.sort(Comparator.comparingLong(r -> r.at("/run/runNumber").asLong()));
		Map<Integer, List<JsonNode>> byStage = new LinkedHashMap<>();
		stages.forEach(s -> byStage.put(s, new ArrayList<>()));
		List<JsonNode> workloads = new ArrayList<>();
		List<JsonNode> unstaged = new ArrayList<>();
		for (JsonNode r : sorted) {
			String kind = r.at("/load/profileKind").asString("");
			Integer stage = stageOf(stages, concurrentUsers(r));
			if (!STAGE_KINDS.contains(kind)) {
				workloads.add(r);
			} else if (stage == null) {
				unstaged.add(r);
			} else {
				byStage.get(stage).add(r);
			}
		}

		ArrayNode stageNodes = root.putArray("stages");
		Integer verified = null;
		Integer verifiedUsers = null;
		boolean chain = true;
		for (int stage : stages) {
			List<JsonNode> runs = byStage.get(stage);
			ObjectNode s = stageNodes.addObject();
			s.put("stage", stage);
			if (runs.isEmpty()) {
				s.put("verdict", "not_run");
				s.put("note", "No run at this stage; pending dedicated hardware. Nothing is extrapolated.");
				chain = false;
				continue;
			}
			JsonNode decisive = runs.get(runs.size() - 1);
			String verdict = evaluate(s, decisive);
			ArrayNode others = s.putArray("earlierRuns");
			runs.subList(0, runs.size() - 1).forEach(o -> others.add(o.at("/run/runNumber").asLong()));
			chain = chain && "pass".equals(verdict);
			if (chain) {
				verified = stage;
				verifiedUsers = concurrentUsers(decisive);
			}
		}
		if (verified == null) {
			root.putNull("verifiedStage");
			root.putNull("verifiedConcurrentUsers");
		} else {
			root.put("verifiedStage", verified);
			root.put("verifiedConcurrentUsers", verifiedUsers);
		}

		ArrayNode workloadNodes = root.putArray("workloads");
		for (JsonNode r : workloads) {
			ObjectNode w = workloadNodes.addObject();
			w.put("kind", r.at("/load/profileKind").asString(""));
			evaluate(w, r);
		}
		ArrayNode unstagedNodes = root.putArray("unstagedRuns");
		for (JsonNode r : unstaged) {
			unstagedNodes.addObject().put("runNumber", r.at("/run/runNumber").asLong())
					.put("concurrentUsers", concurrentUsers(r)).put("reason", "below the first stage");
		}
		negativeControl(root, negativeControl);
		caveats(root.putArray("caveats"), options, negativeControl);
		root.put("summary", summary(verified, verifiedUsers, stages, negativeControl, root));
		return root;
	}

	/** The largest stage at or below {@code users}, or {@code null}. */
	static Integer stageOf(List<Integer> stages, int users) {
		Integer out = null;
		for (int s : stages) {
			if (users >= s) {
				out = s;
			}
		}
		return out;
	}

	private String evaluate(ObjectNode out, JsonNode r) {
		ObjectNode run = out.putObject("run");
		run.put("id", r.at("/run/id").asString()).put("runNumber", r.at("/run/runNumber").asLong())
				.put("label", r.at("/run/label").asString(null)).put("status", r.at("/run/status").asString())
				.put("profileKey", r.at("/load/profileKey").asString(null))
				.put("concurrentUsers", concurrentUsers(r));
		copy(run, "durationSeconds", r.at("/load/durationSeconds"));
		copy(run, "elapsedSeconds", r.at("/run/elapsedSeconds"));
		counts(out.putObject("counts"), r);
		ObjectNode latency = out.putObject("latency");
		put(latency, "requestP95Ms", latency(r, "http_req_duration", "p95"));
		put(latency, "uidlP95Ms", latency(r, "vaadin_uidl_duration", "p95"));
		put(latency, "uidlAvgMs", latency(r, "vaadin_uidl_duration", "avg"));
		put(latency, "serverUidlMeanMs", num(r.at("/server/vaadin/serverUidlMeanMillis")));
		put(latency, "browserLcpP95Ms", latency(r, "browser_lcp", "p95"));

		List<Check> checks = checks(r);
		ArrayNode ca = out.putArray("checks");
		for (Check c : checks) {
			ObjectNode n = ca.addObject();
			n.put("id", c.id()).put("title", c.title()).put("status", c.status().value())
					.put("criterion", c.criterion());
			n.set("evidence", json.valueToTree(c.evidence()));
		}
		ArrayNode findings = out.putArray("findings");
		for (JsonNode f : r.path("findings")) {
			findings.addObject().put("id", f.path("id").asString()).put("severity", f.path("severity").asString())
					.put("title", f.path("title").asString());
		}
		boolean passed = "passed".equals(r.at("/run/status").asString());
		String verdict;
		if (!passed || checks.stream().anyMatch(c -> c.status() == Status.FAIL)) {
			verdict = "fail";
		} else if (checks.stream().anyMatch(c -> c.status() == Status.NOT_MEASURED)) {
			verdict = "incomplete";
		} else {
			verdict = "pass";
		}
		out.put("verdict", verdict);
		return verdict;
	}

	/** Protocol plus browser users; reports written before {@code concurrentUsers} existed sum the two fields. */
	static int concurrentUsers(JsonNode r) {
		JsonNode n = r.at("/load/concurrentUsers");
		return n.isNumber() ? n.asInt() : r.at("/load/peakVus").asInt(0) + r.at("/load/browserUsers").asInt(0);
	}

	/** The four populations section 15 requires to be kept apart, plus the work they produced. */
	private static void counts(ObjectNode n, JsonNode r) {
		n.put("protocolVirtualUsers", r.at("/load/protocolUsers").asInt());
		n.put("realBrowserUsers", r.at("/load/browserUsers").asInt());
		put(n, "authenticatedLogins", num(r.at("/throughput/logins")));
		put(n, "serverSessionsCreated", num(r.at("/server/vaadin/sessionsCreated")));
		put(n, "serverSessionsActiveAtEnd", num(r.at("/server/vaadin/sessionsActive")));
		put(n, "databaseTransactionsCommitted", num(r.at("/server/database/transactionsCommitted")));
		put(n, "databaseTransactionsPerSecond", num(r.at("/server/database/transactionsPerSecond")));
		put(n, "businessOperations", num(r.at("/server/services/calls")));
		put(n, "protocolIterations", num(r.at("/throughput/iterations")));
		put(n, "browserIterations", num(r.at("/throughput/browserIterations")));
		put(n, "httpRequests", num(r.at("/throughput/requests")));
		put(n, "uidlRequests", num(r.at("/throughput/uidlRequests")));
		put(n, "tenants", (double) r.path("tenantResults").size());
	}

	// ------------------------------------------------------------------ section 15 checks

	static List<Check> checks(JsonNode r) {
		List<Check> out = new ArrayList<>();
		Double iterations = num(r.at("/throughput/iterations"));
		Double browserIterations = num(r.at("/throughput/browserIterations"));
		Double uiInits = num(r.at("/throughput/uiInits"));
		Double logins = num(r.at("/throughput/logins"));
		Double clientUidl = num(r.at("/throughput/uidlRequests"));
		JsonNode vaadin = r.at("/server/vaadin");
		Double sessionsCreated = num(vaadin.path("sessionsCreated"));
		Double uisCreated = num(vaadin.path("uisCreated"));
		Double serverUidl = num(vaadin.path("requestsUidl"));
		JsonNode db = r.at("/server/database");
		JsonNode services = r.at("/server/services");
		JsonNode errors = r.path("errors");

		// 1. independent sessions
		double journeys = (iterations == null ? 0 : iterations) + (browserIterations == null ? 0 : browserIterations);
		Map<String, Object> ev = ev("iterations", journeys, "clientUiInits", uiInits, "serverSessionsCreated",
				sessionsCreated, "serverUisCreated", uisCreated);
		out.add(check("sessions", "Independent session establishment",
				"server sessions created >= iterations and server UIs created >= "
						+ pct(SERVER_COVERAGE_MIN) + " of client UI inits",
				ev, sessionsCreated == null || uisCreated == null || uiInits == null || journeys == 0 ? null
						: sessionsCreated >= journeys && uiInits > 0 && uisCreated >= uiInits * SERVER_COVERAGE_MIN));

		// 2. authentication
		out.add(check("authentication", "Successful authentication",
				"successful logins > 0 and >= " + pct(SUCCESS_RATE_MIN) + " of protocol iterations",
				ev("logins", logins, "protocolIterations", iterations),
				logins == null || iterations == null || iterations == 0 ? null
						: logins > 0 && logins >= iterations * SUCCESS_RATE_MIN));

		// 3. Vaadin interactions
		Double uidlOk = num(errors.path("uidlOkRate"));
		Double appErrors = num(errors.path("vaadinAppErrors"));
		out.add(check("vaadin-interactions", "Valid Vaadin interactions",
				"UIDL requests > 0, UIDL ok rate >= " + pct(SUCCESS_RATE_MIN) + ", application errors <= "
						+ pct(ERROR_RATE_MAX) + " of UIDL requests",
				ev("uidlRequests", clientUidl, "uidlOkRate", uidlOk, "vaadinAppErrors", appErrors),
				clientUidl == null || uidlOk == null ? null
						: clientUidl > 0 && uidlOk >= SUCCESS_RATE_MIN
								&& (appErrors == null ? 0 : appErrors) <= clientUidl * ERROR_RATE_MAX));

		// 4. server-side event processing
		out.add(check("server-processing", "Server-side event processing",
				"UIDL requests handled by the server >= " + pct(SERVER_COVERAGE_MIN) + " of those the clients sent",
				ev("clientUidlRequests", clientUidl, "serverUidlRequests", serverUidl),
				clientUidl == null || serverUidl == null || clientUidl == 0 ? null
						: serverUidl >= clientUidl * SERVER_COVERAGE_MIN));

		// 5. business logic
		Double calls = num(services.path("calls"));
		Double serviceErrors = num(services.path("errors"));
		Double outcome = num(errors.path("businessOutcomeRate"));
		Double browserOutcome = num(errors.path("browserWorkflowOkRate"));
		boolean invariantsViolated = false;
		for (JsonNode f : r.path("findings")) {
			invariantsViolated |= "invariant-violations".equals(f.path("id").asString());
		}
		Boolean business = calls == null || (outcome == null && browserOutcome == null) ? null
				: calls > 0 && (serviceErrors == null ? 0 : serviceErrors) <= calls * ERROR_RATE_MAX
						&& (outcome == null || outcome >= SUCCESS_RATE_MIN)
						&& (browserOutcome == null || browserOutcome >= SUCCESS_RATE_MIN);
		if (invariantsViolated) {
			business = false;
		}
		out.add(check("business-logic", "Actual business logic execution",
				"server business operations > 0 with errors <= " + pct(ERROR_RATE_MAX)
						+ ", verified business outcomes >= " + pct(SUCCESS_RATE_MIN)
						+ " and no application invariant violated",
				ev("serviceCalls", calls, "serviceErrors", serviceErrors, "businessOutcomeRate", outcome,
						"browserWorkflowOkRate", browserOutcome, "invariantsViolated", invariantsViolated),
				business));

		// 6. PostgreSQL operations
		boolean writes = false;
		for (JsonNode s : r.at("/load/scenarios")) {
			writes |= s.path("modifiesData").asBoolean(false);
		}
		Double committed = num(db.path("transactionsCommitted"));
		Double fetched = num(db.path("rowsFetched"));
		Double written = sum(num(db.path("rowsInserted")), num(db.path("rowsUpdated")), num(db.path("rowsDeleted")));
		boolean dbError = db.has("error");
		out.add(check("database-operations", "Actual PostgreSQL operations",
				"transactions committed > 0, rows read > 0" + (writes ? ", rows written > 0 (a scenario modifies data)"
						: ""),
				ev("transactionsCommitted", committed, "rowsFetched", fetched, "rowsWritten", written,
						"scenariosModifyData", writes),
				dbError || committed == null || fetched == null || (writes && written == null) ? null
						: committed > 0 && fetched > 0 && (!writes || written > 0)));

		// 7. transaction completion
		Double rolledBack = num(db.path("transactionsRolledBack"));
		Double deadlocks = num(db.path("deadlocks"));
		Double rollbackRatio = committed == null || rolledBack == null || committed + rolledBack == 0 ? null
				: rolledBack / (committed + rolledBack);
		out.add(check("transactions", "Transaction completion",
				"rollback ratio <= " + pct(ERROR_RATE_MAX) + " and no deadlocks",
				ev("transactionsCommitted", committed, "transactionsRolledBack", rolledBack, "rollbackRatio",
						rollbackRatio, "deadlocks", deadlocks),
				rollbackRatio == null || deadlocks == null ? null
						: rollbackRatio <= ERROR_RATE_MAX && deadlocks == 0));

		// 8. error detection
		Double httpFailed = num(errors.path("httpReqFailedRate"));
		Double checksRate = num(errors.path("checksRate"));
		out.add(check("errors", "Correct error detection",
				"errors were measured (HTTP failure and check rates present), HTTP failures <= " + pct(ERROR_RATE_MAX)
						+ ", checks >= " + pct(SUCCESS_RATE_MIN)
						+ "; that failures are detected is proven by the negative control",
				ev("httpReqFailedRate", httpFailed, "checksRate", checksRate),
				httpFailed == null || checksRate == null ? null
						: httpFailed <= ERROR_RATE_MAX && checksRate >= SUCCESS_RATE_MIN));

		// 9. response-time measurement
		Double clientAvg = latency(r, "vaadin_uidl_duration", "avg");
		Double serverMean = num(vaadin.path("serverUidlMeanMillis"));
		Boolean timing = clientAvg == null || serverMean == null ? null
				: clientAvg >= serverMean * CLIENT_SERVER_FLOOR
						&& !(clientAvg - serverMean > BottleneckAnalyzer.CLIENT_SERVER_GAP_MS
								&& clientAvg > serverMean * BottleneckAnalyzer.CLIENT_SERVER_RATIO);
		out.add(check("response-time", "Accurate response-time measurement",
				"client UIDL mean >= " + CLIENT_SERVER_FLOOR + " x server mean (clients cannot be faster than the "
						+ "server) and not > " + BottleneckAnalyzer.CLIENT_SERVER_RATIO + " x and "
						+ fmt(BottleneckAnalyzer.CLIENT_SERVER_GAP_MS) + " ms above it",
				ev("clientUidlAvgMs", clientAvg, "serverUidlMeanMs", serverMean), timing));

		// 10. load generator health
		JsonNode workers = r.path("workers");
		List<String> unhealthy = new ArrayList<>();
		boolean capacityMeasured = !workers.isEmpty();
		for (JsonNode w : workers) {
			if (!"finished".equals(w.path("status").asString())) {
				unhealthy.add(w.path("name").asString() + " " + w.path("status").asString());
			}
			JsonNode c = w.path("capacity");
			if (c.isMissingNode() || c.isNull()) {
				capacityMeasured = false;
			} else if (c.path("saturated").asBoolean(false)) {
				unhealthy.add(w.path("name").asString() + " saturated");
			}
		}
		Double dropped = num(r.at("/throughput/droppedIterations"));
		if (dropped != null && dropped > 0) {
			unhealthy.add(fmt(dropped) + " dropped iterations");
		}
		out.add(check("generator-health", "Load generator health",
				"every worker finished, none saturated (CPU/memory capacity samples), no dropped iterations",
				ev("workers", workers.size(), "problems", unhealthy.isEmpty() ? null : String.join("; ", unhealthy),
						"capacitySampled", capacityMeasured),
				!unhealthy.isEmpty() ? Boolean.FALSE : capacityMeasured ? Boolean.TRUE : null));
		return out;
	}

	private void negativeControl(ObjectNode root, JsonNode r) {
		if (r == null) {
			root.putNull("negativeControl");
			return;
		}
		ObjectNode n = root.putObject("negativeControl");
		n.put("runNumber", r.at("/run/runNumber").asLong()).put("label", r.at("/run/label").asString(null))
				.put("status", r.at("/run/status").asString());
		JsonNode errors = r.path("errors");
		Double httpFailed = num(errors.path("httpReqFailedRate"));
		Double checksRate = num(errors.path("checksRate"));
		Double outcome = num(errors.path("businessOutcomeRate"));
		Double iterations = num(r.at("/throughput/iterations"));
		Double logins = num(r.at("/throughput/logins"));
		boolean detected = (httpFailed != null && httpFailed > 0) || (checksRate != null && checksRate < 1)
				|| (outcome != null && outcome < 1)
				|| (iterations != null && iterations > 0 && (logins == null ? 0 : logins) < iterations);
		boolean failedRun = "failed".equals(r.at("/run/status").asString());
		n.put("errorsDetected", detected);
		n.put("status", detected && failedRun ? "pass" : "fail");
		n.put("criterion", "a run built to fail must show the failures in its metrics and be marked failed");
		n.set("evidence", json.valueToTree(ev("runStatus", r.at("/run/status").asString(), "httpReqFailedRate",
				httpFailed, "checksRate", checksRate, "businessOutcomeRate", outcome, "iterations", iterations,
				"logins", logins)));
	}

	private static void caveats(ArrayNode out, Options options, JsonNode negativeControl) {
		out.add("A stage counts as verified only when its newest run passed its thresholds and every check passed; "
				+ "'not measured' is not a pass.");
		out.add("Protocol virtual users replay recorded Vaadin traffic; they do not render pages. Real browser users "
				+ "are counted separately.");
		out.add("Stages without a run are pending; capacity is never extrapolated from lower stages.");
		if (options.sharedHost()) {
			out.add("Load generators shared the host with the application under test, so the measured capacity is a "
					+ "lower bound for this workstation, not a statement about production hardware.");
		}
		if (negativeControl == null) {
			out.add("No negative-control run was supplied, so error detection is not demonstrated.");
		}
	}

	private static String summary(Integer verified, Integer users, List<Integer> stages, JsonNode negativeControl,
			ObjectNode root) {
		int max = stages.isEmpty() ? 0 : stages.get(stages.size() - 1);
		StringBuilder b = new StringBuilder();
		if (verified == null) {
			b.append("No stage was verified.");
		} else {
			b.append("Verified up to the ").append(verified).append("-user stage (").append(users)
					.append(" concurrent users).");
		}
		long pending = 0;
		for (JsonNode s : root.path("stages")) {
			if ("not_run".equals(s.path("verdict").asString())) {
				pending++;
			}
		}
		if (verified == null || verified < max) {
			b.append(" Target ").append(max).append(" users is not verified");
			b.append(pending > 0 ? "; " + pending + " stage(s) not run yet." : ".");
		}
		if (negativeControl != null) {
			b.append(" Negative control: ").append(root.at("/negativeControl/status").asString()).append('.');
		}
		return b.toString();
	}

	// ------------------------------------------------------------------ helpers

	private static Check check(String id, String title, String criterion, Map<String, Object> evidence,
			Boolean ok) {
		return new Check(id, title, ok == null ? Status.NOT_MEASURED : ok ? Status.PASS : Status.FAIL, criterion,
				evidence);
	}

	private static Double latency(JsonNode r, String metric, String stat) {
		for (JsonNode row : r.path("latency")) {
			if (metric.equals(row.path("metric").asString()) && MetricIndex.RUN.equals(row.path("scope").asString())) {
				return num(row.path(stat));
			}
		}
		return null;
	}

	private static Double num(JsonNode n) {
		return n != null && n.isNumber() ? n.asDouble() : null;
	}

	private static Double sum(Double... values) {
		Double out = null;
		for (Double v : values) {
			if (v != null) {
				out = (out == null ? 0 : out) + v;
			}
		}
		return out;
	}

	private static void put(ObjectNode n, String field, Double v) {
		if (v != null) {
			n.put(field, v);
		}
	}

	private static void copy(ObjectNode n, String field, JsonNode v) {
		if (v != null && !v.isMissingNode() && !v.isNull()) {
			n.set(field, v);
		}
	}

	private static Map<String, Object> ev(Object... kv) {
		Map<String, Object> m = new LinkedHashMap<>();
		for (int i = 0; i < kv.length; i += 2) {
			m.put((String) kv[i], kv[i + 1] instanceof Double d ? BottleneckAnalyzer.round(d) : kv[i + 1]);
		}
		return m;
	}

	private static String pct(double v) {
		return BottleneckAnalyzer.pct(v);
	}

	private static String fmt(double v) {
		return BottleneckAnalyzer.fmt(v);
	}
}
