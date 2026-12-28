package com.iyensoft.loadtest.browser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.iyensoft.loadtest.playwright.DataPartition;
import com.iyensoft.loadtest.worker.core.RunSupport;

import tools.jackson.databind.JsonNode;

/**
 * What this worker runs, derived from its assignment: its browser users and their global numbering, the run's
 * duration, and the Playwright scenarios with their weights, data, secrets and assertions.
 *
 * @param firstUserIndex global index of this worker's first browser user; users of all workers are numbered
 *                       0..engineVus-1 so per-vu data partitions never overlap across workers
 * @param rampSeconds    browser starts are spread evenly over this time
 */
public record BrowserPlan(String baseUrl, int users, int firstUserIndex, int workerIndex, int workerCount,
		long durationSeconds, long rampSeconds, List<ScenarioPlan> scenarios) {

	public static final String ENGINE = "playwright";
	static final double DEFAULT_MIN_WORKFLOW_OK = 0.99;
	static final long DEFAULT_PAUSE_MS = 1000;

	/** A threshold on a metric this worker produces; {@code stat} defaults by metric kind (rate, p95, count). */
	public record Assertion(String metric, String stat, Double min, Double max) {

		boolean passes(double value) {
			return (min == null || value >= min) && (max == null || value <= max);
		}

		@Override
		public String toString() {
			return metric + "." + stat + (min != null ? " >= " + min : "") + (max != null ? " <= " + max : "");
		}
	}

	public record DataRef(String source, DataPartition partition) {
	}

	/**
	 * @param pauseMs pause between two iterations of one browser user ({@code thinkTime.pageMs} of the scenario or
	 *                profile)
	 */
	public record ScenarioPlan(String key, String versionId, int weight, String jar, String className,
			Map<String, DataRef> data, List<RunSupport.SecretNeed> secrets, List<Assertion> assertions,
			long pauseMs) {
	}

	public static BrowserPlan of(JsonNode assignment) {
		JsonNode configuration = assignment.path("configuration");
		JsonNode workload = configuration.path("workload");
		List<ScenarioPlan> scenarios = new ArrayList<>();
		for (JsonNode s : configuration.path("scenarios")) {
			if (ENGINE.equals(s.path("engine").asString())) {
				scenarios.add(scenario(s, workload.path("definition")));
			}
		}
		if (scenarios.isEmpty()) {
			throw new IllegalArgumentException("the run has no playwright scenarios");
		}
		String baseUrl = configuration.path("environment").path("baseUrl").asString("");
		if (baseUrl.isBlank()) {
			throw new IllegalArgumentException("the run environment has no baseUrl");
		}
		long duration = workload.path("durationSeconds").asLong(0);
		if (duration <= 0) {
			throw new IllegalArgumentException("workload.durationSeconds must be positive");
		}
		int users = assignment.path("assignedVus").asInt(0);
		if (users <= 0) {
			throw new IllegalArgumentException("no browser users assigned to this worker");
		}
		int engineVus = assignment.path("engineVus").asInt(users);
		int first = (int) Math.round(segmentStart(assignment.path("executionSegment").asString("0:1")) * engineVus);
		return new BrowserPlan(baseUrl, users, first, assignment.path("workerIndex").asInt(0),
				Math.max(1, assignment.path("workerCount").asInt(1)), duration, Math.min(60, duration / 10), scenarios);
	}

	/** The same plan with the ramp capped (worker setting). */
	public BrowserPlan withMaxRamp(long maxRampSeconds) {
		return new BrowserPlan(baseUrl, users, firstUserIndex, workerIndex, workerCount, durationSeconds,
				Math.min(rampSeconds, maxRampSeconds), scenarios);
	}

	/**
	 * Global iteration number of this worker's {@code localIteration}-th iteration: workers interleave, so
	 * per-iteration data partitions never overlap across workers.
	 */
	public long globalIteration(long localIteration) {
		return localIteration * workerCount + workerIndex;
	}

	/** Weighted round robin over the scenarios, deterministic in the global iteration. */
	public ScenarioPlan pick(long iteration) {
		int total = scenarios.stream().mapToInt(ScenarioPlan::weight).sum();
		long slot = Math.floorMod(iteration, total);
		for (ScenarioPlan s : scenarios) {
			slot -= s.weight();
			if (slot < 0) {
				return s;
			}
		}
		return scenarios.getLast();
	}

	/** Start delay of local user {@code local}, spreading the starts evenly over the ramp. */
	public long startDelayMs(int local) {
		return users <= 1 ? 0 : rampSeconds * 1000 * local / users;
	}

	/** All assertions of all scenarios; the default {@code browser_workflow_ok >= 0.99} if none target browsers. */
	public List<Assertion> assertions() {
		List<Assertion> all = new ArrayList<>();
		scenarios.forEach(s -> all.addAll(s.assertions()));
		if (all.stream().noneMatch(a -> a.metric().equals(Metrics.WORKFLOW_OK))) {
			all.add(new Assertion(Metrics.WORKFLOW_OK, "rate", DEFAULT_MIN_WORKFLOW_OK, null));
		}
		return all;
	}

	static double segmentStart(String segment) {
		String start = segment.contains(":") ? segment.substring(0, segment.indexOf(':')) : "0";
		if (start.isBlank()) {
			return 0;
		}
		int slash = start.indexOf('/');
		return slash < 0 ? Double.parseDouble(start)
				: Double.parseDouble(start.substring(0, slash)) / Double.parseDouble(start.substring(slash + 1));
	}

	private static ScenarioPlan scenario(JsonNode s, JsonNode workloadDefinition) {
		String key = s.path("key").asString();
		JsonNode def = s.path("definition");
		JsonNode script = def.path("script");
		String jar = script.path("ref").asString("");
		if (!RunSupport.FILE_NAME.matcher(jar).matches() || !jar.endsWith(".jar")) {
			throw new IllegalArgumentException("scenario " + key + ": script.ref must be a .jar file name");
		}
		String className = script.path("className").asString("");
		if (className.isBlank()) {
			throw new IllegalArgumentException("scenario " + key + ": script.className is required");
		}
		Map<String, DataRef> data = new LinkedHashMap<>();
		for (Map.Entry<String, JsonNode> e : def.path("data").properties()) {
			String source = e.getValue().path("source").asString("");
			if (!RunSupport.FILE_NAME.matcher(source).matches()) {
				throw new IllegalArgumentException("scenario " + key + ": data set " + e.getKey()
						+ " must name an uploaded file");
			}
			data.put(e.getKey(), new DataRef(source, DataPartition.of(e.getValue().path("partition").asString(null))));
		}
		List<Assertion> assertions = new ArrayList<>();
		for (JsonNode a : def.path("assertions")) {
			String metric = a.path("metric").asString("");
			if (Metrics.KINDS.containsKey(metric)) {
				assertions.add(new Assertion(metric, a.path("stat").asString(Metrics.defaultStat(metric)),
						a.hasNonNull("min") ? a.path("min").asDouble() : null,
						a.hasNonNull("max") ? a.path("max").asDouble() : null));
			}
		}
		JsonNode pause = def.path("thinkTime").path("pageMs");
		if (pause.isMissingNode()) {
			pause = workloadDefinition.path("thinkTime").path("pageMs");
		}
		return new ScenarioPlan(key, s.path("versionId").asString(), Math.max(1, s.path("weight").asInt(1)), jar,
				className, data, RunSupport.secretNeeds(key, def), assertions,
				pause.isNumber() ? pause.asLong() : DEFAULT_PAUSE_MS);
	}
}
