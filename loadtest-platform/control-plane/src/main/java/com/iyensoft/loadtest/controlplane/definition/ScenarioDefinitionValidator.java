package com.iyensoft.loadtest.controlplane.definition;

import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.optInt;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.optString;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.optThinkTime;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.requireString;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.iyensoft.loadtest.controlplane.domain.CredentialPurpose;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.domain.WorkerKind;

import tools.jackson.databind.JsonNode;

/**
 * Validates scenario definition format version 1 (see docs/control-plane.md). Readers must keep accepting
 * every older format version so stored scenarios and historical runs stay usable.
 *
 * <pre>
 * {
 *   "formatVersion": 1,
 *   "engine": "k6",                                    // or "playwright"
 *   "script": { "type": "vaadin-k6", "ref": "customer-edit.js" },
 *             // playwright: { "type": "playwright-java", "ref": "scenarios.jar", "className": "com.x.MyScenario" }
 *   "steps": [ { "name": "Authenticate" }, { "name": "Save customer", "thinkTimeMs": 1500 } ],
 *   "thinkTime": { "actionMs": 1500, "pageMs": 3000 },
 *   "data": { "users": { "source": "users.csv", "partition": "per-vu" },
 *             "rows":  { "source": "customers.csv", "partition": "per-iteration" } },
 *   "secrets": [ { "env": "CRM_TEST_PASSWORD", "credential": "test-users" } ],   // filled by the worker
 *   "assertions": [ { "type": "business-outcome", "metric": "business_outcome_ok", "min": 0.99 } ]
 * }
 * </pre>
 */
public final class ScenarioDefinitionValidator {

	public static final int FORMAT_VERSION = 1;
	public static final String PLAYWRIGHT_SCRIPT_TYPE = "playwright-java";

	private static final Set<String> PARTITIONS = Set.of("per-vu", "per-iteration", "per-tenant", "shared");
	private static final Pattern ENV_NAME = Pattern.compile("^[A-Z_][A-Z0-9_]{0,63}$");
	private static final Pattern CLASS_NAME = Pattern
			.compile("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)+$");

	private ScenarioDefinitionValidator() {
	}

	/** Validates and returns the engine the scenario needs. */
	public static WorkerKind validate(JsonNode def, boolean modifiesData) {
		List<String> errors = new ArrayList<>();
		if (def == null || !def.isObject()) {
			throw new ValidationException("scenario definition must be a JSON object");
		}
		Integer format = optInt(def, "formatVersion", 1, "$", errors);
		if (format != null && format != FORMAT_VERSION) {
			errors.add("$.formatVersion " + format + " is not supported; supported: " + FORMAT_VERSION);
		}
		WorkerKind engine = null;
		String engineValue = requireString(def, "engine", "$", errors);
		if (engineValue != null) {
			try {
				engine = WorkerKind.of(engineValue);
			}
			catch (ValidationException e) {
				errors.add("$.engine " + e.getMessage());
			}
		}
		JsonNode script = def.get("script");
		if (script == null || !script.isObject()) {
			errors.add("$.script is required and must be an object with a ref");
		}
		else {
			String ref = requireString(script, "ref", "$.script", errors);
			String type = optString(script, "type", "$.script", errors);
			if (engine == WorkerKind.PLAYWRIGHT) {
				validatePlaywrightScript(script, ref, type, errors);
			}
		}
		validateSteps(def.get("steps"), errors);
		optThinkTime(def, "$", errors);
		validateData(def.get("data"), modifiesData, errors);
		validateSecrets(def.get("secrets"), errors);
		JsonNode assertions = def.get("assertions");
		if (assertions != null && !assertions.isArray()) {
			errors.add("$.assertions must be an array");
		}
		errors.addAll(SecretScanner.scan(def));
		ValidationException.throwIfAny(errors);
		return engine;
	}

	/**
	 * Playwright scenarios are a JAR artifact holding a {@code BrowserScenario} implementation; the browser worker
	 * loads {@code className} from it.
	 */
	private static void validatePlaywrightScript(JsonNode script, String ref, String type, List<String> errors) {
		if (type != null && !PLAYWRIGHT_SCRIPT_TYPE.equals(type)) {
			errors.add("$.script.type must be " + PLAYWRIGHT_SCRIPT_TYPE + " for the playwright engine");
		}
		if (ref != null && !ref.endsWith(".jar")) {
			errors.add("$.script.ref must name a .jar artifact for the playwright engine");
		}
		String className = requireString(script, "className", "$.script", errors);
		if (className != null && !CLASS_NAME.matcher(className).matches()) {
			errors.add("$.script.className must be a fully qualified Java class name");
		}
	}

	private static void validateSteps(JsonNode steps, List<String> errors) {
		if (steps == null || steps.isNull()) {
			return;
		}
		if (!steps.isArray()) {
			errors.add("$.steps must be an array");
			return;
		}
		for (int i = 0; i < steps.size(); i++) {
			JsonNode step = steps.get(i);
			String path = "$.steps[" + i + "]";
			if (!step.isObject()) {
				errors.add(path + " must be an object");
				continue;
			}
			requireString(step, "name", path, errors);
			optInt(step, "thinkTimeMs", 0, path, errors);
		}
	}

	/** Environment variables a worker fills from the run environment's credential references (never values). */
	private static void validateSecrets(JsonNode secrets, List<String> errors) {
		if (secrets == null || secrets.isNull()) {
			return;
		}
		if (!secrets.isArray()) {
			errors.add("$.secrets must be an array of {env, credential}");
			return;
		}
		for (int i = 0; i < secrets.size(); i++) {
			JsonNode s = secrets.get(i);
			String path = "$.secrets[" + i + "]";
			String env = requireString(s, "env", path, errors);
			if (env != null && !ENV_NAME.matcher(env).matches()) {
				errors.add(path + ".env must be an environment variable name matching " + ENV_NAME.pattern());
			}
			String credential = requireString(s, "credential", path, errors);
			if (credential != null) {
				try {
					CredentialPurpose.of(credential);
				}
				catch (ValidationException e) {
					errors.add(path + ".credential " + e.getMessage());
				}
			}
		}
	}

	/** Prevents all virtual users from editing the same records unless contention is the point of the test. */
	private static void validateData(JsonNode data, boolean modifiesData, List<String> errors) {
		if (data == null || data.isNull()) {
			return;
		}
		if (!data.isObject()) {
			errors.add("$.data must be an object of named data sets");
			return;
		}
		for (Map.Entry<String, JsonNode> e : data.properties()) {
			String path = "$.data." + e.getKey();
			JsonNode set = e.getValue();
			if (!set.isObject()) {
				errors.add(path + " must be an object with source and partition");
				continue;
			}
			requireString(set, "source", path, errors);
			String partition = optString(set, "partition", path, errors);
			if (partition != null && !PARTITIONS.contains(partition)) {
				errors.add(path + ".partition must be one of per-vu, per-iteration, per-tenant, shared");
			}
			boolean deliberate = set.path("allowSharedRecords").asBoolean(false);
			if ("shared".equals(partition) && modifiesData && !deliberate) {
				errors.add(path + " is shared by all virtual users but the scenario modifies data; use per-vu or "
						+ "per-iteration or per-tenant, or set allowSharedRecords: true for a deliberate contention test");
			}
		}
	}
}
