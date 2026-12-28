package com.iyensoft.loadtest.worker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.iyensoft.loadtest.worker.core.RunSupport;
import com.iyensoft.loadtest.worker.core.RunSupport.SecretNeed;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Turns a run's frozen configuration into one k6 test for this engine: a wrapper script that imports every k6
 * scenario module, plus k6 options derived from the workload profile.
 *
 * <p>
 * The profile describes the whole run at {@code workload.peakVus}. The control plane gives the k6 engine
 * {@code engineVus} of them; they are divided between the k6 scenarios by weight (largest remainder, at least one
 * each) and every executor value that counts users or arrivals is scaled by the scenario's share. Each worker then
 * runs the same test with its own {@code --execution-segment}, so k6 splits every scenario consistently and VU and
 * iteration ids stay unique across workers.
 * </p>
 * <p>
 * With a {@code tenantDistribution} each scenario's share is further divided by tenant percentage (strictly
 * proportional, so a 0% or rounded-away tenant gets no k6 scenario). The parts become k6 scenarios
 * {@code <key>--<tenant>} with env {@code TENANT} and tag {@code tenant}, so scripts pick that tenant's data and every
 * sample is attributable to it.
 * </p>
 */
public final class WorkloadScheduler {

	public static final String WRAPPER = "run.js";
	static final List<String> TREND_STATS = List.of("avg", "min", "med", "p(90)", "p(95)", "p(99)", "max");
	/** Separates a scenario key from the tenant in generated k6 scenario names: {@code <key>--<tenant>}. */
	public static final String TENANT_SEPARATOR = "--";
	private static final Pattern SCRIPT_REF = RunSupport.FILE_NAME;
	private static final Pattern TENANT_KEY = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.-]{0,63}$");

	/** One k6 scenario of the run; its files are downloaded into {@code <key>/}. */
	public record ScenarioPlan(String key, String versionId, String script, int peakVus,
			List<SecretNeed> secrets) {
	}

	/** @param environment non-secret variables for k6 ({@code BASE_URL}, think times) */
	public record Plan(List<ScenarioPlan> scenarios, String wrapper, Map<String, String> environment) {

		public List<SecretNeed> secrets() {
			Map<String, SecretNeed> byEnv = new LinkedHashMap<>();
			scenarios.forEach(s -> s.secrets().forEach(n -> byEnv.putIfAbsent(n.env(), n)));
			return List.copyOf(byEnv.values());
		}
	}

	private WorkloadScheduler() {
	}

	public static Plan plan(JsonNode configuration, int runNumber, int engineVus, JsonMapper json) {
		JsonNode workload = configuration.path("workload");
		JsonNode profile = workload.path("definition");
		int peak = workload.path("peakVus").asInt(0);
		if (peak <= 0) {
			throw new IllegalArgumentException("workload.peakVus must be positive");
		}
		if (engineVus <= 0) {
			throw new IllegalArgumentException("engineVus must be positive");
		}
		List<JsonNode> k6 = new ArrayList<>();
		for (JsonNode s : configuration.path("scenarios")) {
			if ("k6".equals(s.path("engine").asString(""))) {
				k6.add(s);
			}
		}
		if (k6.isEmpty()) {
			throw new IllegalArgumentException("the run has no k6 scenarios");
		}
		int[] shares = split(engineVus, k6.stream().mapToInt(s -> Math.max(1, s.path("weight").asInt(1))).toArray());
		Map<String, Integer> tenants = tenantDistribution(profile);
		// rounding left-overs continue where the previous scenario's stopped, so no tenant loses every tie
		int tieOffset = 0;

		List<ScenarioPlan> plans = new ArrayList<>();
		ObjectNode options = json.createObjectNode();
		ObjectNode scenarios = options.putObject("scenarios");
		ObjectNode thresholds = options.putObject("thresholds");
		copyThresholds(profile.path("thresholds"), thresholds);
		for (int i = 0; i < k6.size(); i++) {
			JsonNode s = k6.get(i);
			String key = s.path("key").asString();
			JsonNode definition = s.path("definition");
			String script = definition.path("script").path("ref").asString("");
			if (!SCRIPT_REF.matcher(script).matches() || !script.endsWith(".js")) {
				throw new IllegalArgumentException("scenario " + key + ": script.ref must be a .js file name, was '"
						+ script + "'");
			}
			if (tenants.isEmpty()) {
				ObjectNode executor = executor(profile, (double) shares[i] / peak, json);
				executor.put("exec", "run_" + i);
				scenarios.set(key, executor);
				addAssertions(key, definition.path("assertions"), thresholds);
			}
			else {
				int[] tenantShares = apportion(shares[i], tenants.values().stream().mapToInt(Integer::intValue).toArray(),
						false, tieOffset);
				tieOffset += shares[i];
				int t = 0;
				for (String tenant : tenants.keySet()) {
					int vus = tenantShares[t++];
					if (vus == 0) {
						continue;
					}
					String name = key + TENANT_SEPARATOR + tenant;
					ObjectNode executor = executor(profile, (double) vus / peak, json);
					executor.put("exec", "run_" + i);
					executor.putObject("env").put("TENANT", tenant);
					executor.putObject("tags").put("tenant", tenant);
					scenarios.set(name, executor);
					addAssertions(name, definition.path("assertions"), thresholds);
				}
			}
			plans.add(new ScenarioPlan(key, s.path("versionId").asString(), script, shares[i],
					RunSupport.secretNeeds(key, definition)));
		}
		options.set("summaryTrendStats", json.valueToTree(TREND_STATS));

		Map<String, String> environment = new LinkedHashMap<>();
		environment.put("BASE_URL", configuration.path("environment").path("baseUrl").asString());
		JsonNode think = profile.path("thinkTime");
		if (!think.isObject()) {
			think = k6.get(0).path("definition").path("thinkTime");
		}
		if (think.path("actionMs").isNumber()) {
			environment.put("ACTION_THINK_MS", Integer.toString(think.path("actionMs").asInt()));
		}
		if (think.path("pageMs").isNumber()) {
			environment.put("PAGE_THINK_MS", Integer.toString(think.path("pageMs").asInt()));
		}
		return new Plan(List.copyOf(plans), wrapper(configuration, runNumber, plans, options, json), environment);
	}

	/** The profile's {@code tenantDistribution} in declaration order; empty when the profile has none. */
	static Map<String, Integer> tenantDistribution(JsonNode profile) {
		Map<String, Integer> result = new LinkedHashMap<>();
		JsonNode distribution = profile.path("tenantDistribution");
		for (String tenant : distribution.propertyNames()) {
			if (!TENANT_KEY.matcher(tenant).matches()) {
				throw new IllegalArgumentException("tenantDistribution: invalid tenant key '" + tenant + "'");
			}
			result.put(tenant, Math.max(0, distribution.path(tenant).asInt(0)));
		}
		if (!result.isEmpty() && result.values().stream().mapToInt(Integer::intValue).sum() <= 0) {
			throw new IllegalArgumentException("tenantDistribution must give some tenant a positive share");
		}
		return result;
	}

	/** Largest-remainder split of {@code total} by weight, at least one each while there are enough. */
	static int[] split(int total, int[] weights) {
		return apportion(total, weights, true);
	}

	/**
	 * Largest-remainder split of {@code total} by weight; with {@code atLeastOne} every part gets one first while
	 * there are enough, otherwise parts are strictly proportional and may be zero.
	 */
	static int[] apportion(int total, int[] weights, boolean atLeastOne) {
		return apportion(total, weights, atLeastOne, 0);
	}

	/**
	 * Largest-remainder split. Equal remainders go to the first index from {@code firstTie} on (cyclically), so
	 * callers splitting several totals by the same weights can rotate who gets the rounding.
	 */
	static int[] apportion(int total, int[] weights, boolean atLeastOne, int firstTie) {
		int n = weights.length;
		int[] result = new int[n];
		int minimum = atLeastOne && total >= n ? 1 : 0;
		int rest = total - minimum * n;
		long sum = 0;
		for (int w : weights) {
			sum += w;
		}
		double[] remainders = new double[n];
		int given = 0;
		for (int i = 0; i < n; i++) {
			double exact = (double) rest * weights[i] / sum;
			result[i] = minimum + (int) Math.floor(exact);
			remainders[i] = exact - Math.floor(exact);
			given += (int) Math.floor(exact);
		}
		for (int left = rest - given; left > 0; left--) {
			int best = -1;
			for (int k = 0; k < n; k++) {
				int i = Math.floorMod(firstTie + k, n);
				if (best < 0 || remainders[i] > remainders[best]) {
					best = i;
				}
			}
			result[best]++;
			remainders[best] = -1;
		}
		return result;
	}

	static ObjectNode executor(JsonNode profile, double factor, JsonMapper json) {
		String type = profile.path("executor").asString("");
		ObjectNode e = json.createObjectNode().put("executor", type);
		switch (type) {
			case "constant-vus" -> {
				e.put("vus", scale(profile.path("vus").asInt(), factor));
				e.put("duration", profile.path("duration").asString());
			}
			case "ramping-vus" -> {
				e.put("startVUs", scale(profile.path("startVUs").asInt(0), factor));
				e.set("stages", stages(profile.path("stages"), factor, json));
				copy(profile, e, "gracefulRampDown");
			}
			case "constant-arrival-rate" -> {
				e.put("rate", scale(profile.path("rate").asInt(), factor));
				copy(profile, e, "timeUnit");
				e.put("duration", profile.path("duration").asString());
				arrivalVus(profile, e, factor);
			}
			case "ramping-arrival-rate" -> {
				e.put("startRate", scale(profile.path("startRate").asInt(0), factor));
				copy(profile, e, "timeUnit");
				e.set("stages", stages(profile.path("stages"), factor, json));
				arrivalVus(profile, e, factor);
			}
			default -> throw new IllegalArgumentException("unsupported executor '" + type + "'");
		}
		copy(profile, e, "gracefulStop");
		return e;
	}

	/** Zero stays zero (ramps to and from nothing); anything else keeps at least one. */
	static int scale(int value, double factor) {
		return value <= 0 ? 0 : Math.max(1, (int) Math.round(value * factor));
	}

	private static ArrayNode stages(JsonNode stages, double factor, JsonMapper json) {
		ArrayNode result = json.createArrayNode();
		for (JsonNode stage : stages) {
			result.addObject().put("duration", stage.path("duration").asString())
					.put("target", scale(stage.path("target").asInt(), factor));
		}
		return result;
	}

	private static void arrivalVus(JsonNode profile, ObjectNode e, double factor) {
		e.put("preAllocatedVUs", scale(profile.path("preAllocatedVUs").asInt(1), factor));
		if (profile.path("maxVUs").isNumber()) {
			e.put("maxVUs", scale(profile.path("maxVUs").asInt(), factor));
		}
	}

	private static void copy(JsonNode from, ObjectNode to, String field) {
		if (from.path(field).isString()) {
			to.put(field, from.path(field).asString());
		}
	}

	private static void copyThresholds(JsonNode profileThresholds, ObjectNode thresholds) {
		for (String metric : profileThresholds.propertyNames()) {
			ArrayNode expressions = thresholds.putArray(metric);
			profileThresholds.path(metric).forEach(x -> expressions.add(x.asString()));
		}
	}

	/** {@code {metric, stat?, min?, max?}} becomes a threshold on the scenario's sub-metric. */
	private static void addAssertions(String key, JsonNode assertions, ObjectNode thresholds) {
		for (JsonNode a : assertions) {
			String metric = a.path("metric").asString(null);
			if (metric == null && "business-outcome".equals(a.path("type").asString(""))) {
				metric = "business_outcome_ok";
			}
			if (metric == null || !metric.matches("^[a-z][a-z0-9_]*$")) {
				continue;
			}
			String stat = a.path("stat").asString("rate");
			String name = metric + "{scenario:" + key + "}";
			ArrayNode expressions = thresholds.has(name) ? (ArrayNode) thresholds.get(name) : thresholds.putArray(name);
			if (a.path("min").isNumber()) {
				expressions.add(stat + ">=" + number(a.path("min").asDouble()));
			}
			if (a.path("max").isNumber()) {
				expressions.add(stat + "<=" + number(a.path("max").asDouble()));
			}
			if (expressions.isEmpty()) {
				thresholds.remove(name);
			}
		}
	}

	private static String number(double value) {
		return value == Math.rint(value) ? Long.toString((long) value) : String.format(Locale.ROOT, "%s", value);
	}

	private static String wrapper(JsonNode configuration, int runNumber, List<ScenarioPlan> plans, ObjectNode options,
			JsonMapper json) {
		StringBuilder js = new StringBuilder();
		js.append("// Generated by the k6 worker for run #").append(runNumber).append(" (")
				.append(configuration.path("workload").path("profileKey").asString()).append("). Do not edit.\n");
		for (int i = 0; i < plans.size(); i++) {
			ScenarioPlan p = plans.get(i);
			js.append("import * as s").append(i).append(" from ")
					.append(json.writeValueAsString("./" + p.key() + "/" + p.script())).append(";\n");
		}
		js.append("\nexport const options = ").append(json.writerWithDefaultPrettyPrinter().writeValueAsString(options))
				.append(";\n\n");
		js.append("export function setup() {\n\tconst data = {};\n");
		for (int i = 0; i < plans.size(); i++) {
			js.append("\tif (typeof s").append(i).append(".setup === 'function') {\n\t\tdata.s").append(i)
					.append(" = s").append(i).append(".setup();\n\t}\n");
		}
		js.append("\treturn data;\n}\n");
		for (int i = 0; i < plans.size(); i++) {
			js.append("\nexport function run_").append(i).append("(data) {\n\treturn s").append(i)
					.append(".default(data.s").append(i).append(");\n}\n");
		}
		return js.toString();
	}
}
