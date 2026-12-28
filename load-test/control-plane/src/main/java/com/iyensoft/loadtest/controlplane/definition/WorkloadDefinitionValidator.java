package com.iyensoft.loadtest.controlplane.definition;

import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.optDuration;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.optInt;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.optThinkTime;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.requireDuration;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.requireInt;
import static com.iyensoft.loadtest.controlplane.definition.JsonChecks.requireString;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.iyensoft.loadtest.controlplane.domain.ValidationException;

import tools.jackson.databind.JsonNode;

/**
 * Validates workload profile format version 1, which maps onto k6 executors (spec section 10).
 *
 * <pre>
 * ramping-vus            stages[{duration,target}], startVUs?, gracefulRampDown?
 * constant-vus           vus, duration
 * constant-arrival-rate  rate, timeUnit?, duration, preAllocatedVUs, maxVUs?
 * ramping-arrival-rate   startRate?, timeUnit?, stages[{duration,target}], preAllocatedVUs, maxVUs?
 * common                 thinkTime{actionMs,pageMs}?, maxSessionDuration?, tenantDistribution{key:percent}?,
 *                        thresholds{metric:[expr]}?, browserUsers? (real browsers for Playwright scenarios,
 *                        at most 1000, default 0)
 * </pre>
 */
public final class WorkloadDefinitionValidator {

	public static final int FORMAT_VERSION = 1;
	public static final int MAX_BROWSER_USERS = 1000;

	private WorkloadDefinitionValidator() {
	}

	public static WorkloadShape validate(JsonNode def) {
		if (def == null || !def.isObject()) {
			throw new ValidationException("workload definition must be a JSON object");
		}
		List<String> errors = new ArrayList<>();
		String executor = requireString(def, "executor", "$", errors);
		int peak = 0;
		double seconds = 0;
		if (executor != null) {
			switch (executor) {
				case "constant-vus" -> {
					Integer vus = requireInt(def, "vus", 1, "$", errors);
					Double d = requireDuration(def, "duration", "$", errors);
					peak = vus == null ? 0 : vus;
					seconds = d == null ? 0 : d;
				}
				case "ramping-vus" -> {
					Integer start = optInt(def, "startVUs", 0, "$", errors);
					Stages s = stages(def, errors);
					peak = Math.max(start == null ? 0 : start, s.maxTarget());
					seconds = s.seconds();
					optDuration(def, "gracefulRampDown", "$", errors);
					if (s.valid() && peak == 0) {
						errors.add("$.stages never reach a target above 0 virtual users");
					}
				}
				case "constant-arrival-rate" -> {
					requireInt(def, "rate", 1, "$", errors);
					optDuration(def, "timeUnit", "$", errors);
					Double d = requireDuration(def, "duration", "$", errors);
					peak = arrivalRateVus(def, errors);
					seconds = d == null ? 0 : d;
				}
				case "ramping-arrival-rate" -> {
					optInt(def, "startRate", 0, "$", errors);
					optDuration(def, "timeUnit", "$", errors);
					Stages s = stages(def, errors);
					peak = arrivalRateVus(def, errors);
					seconds = s.seconds();
				}
				default -> errors.add("$.executor must be one of constant-vus, ramping-vus, constant-arrival-rate, "
						+ "ramping-arrival-rate");
			}
		}
		optDuration(def, "gracefulStop", "$", errors);
		optDuration(def, "maxSessionDuration", "$", errors);
		optThinkTime(def, "$", errors);
		Integer browserUsers = optInt(def, "browserUsers", 0, "$", errors);
		if (browserUsers != null && browserUsers > MAX_BROWSER_USERS) {
			errors.add("$.browserUsers must be at most " + MAX_BROWSER_USERS
					+ "; browser load complements protocol load, it does not replace it");
		}
		validateTenantDistribution(def.get("tenantDistribution"), errors);
		JsonNode thresholds = def.get("thresholds");
		if (thresholds != null && !thresholds.isObject()) {
			errors.add("$.thresholds must be an object of metric name to threshold expressions");
		}
		errors.addAll(SecretScanner.scan(def));
		ValidationException.throwIfAny(errors);
		return new WorkloadShape(executor, peak, Math.round(seconds), browserUsers == null ? 0 : browserUsers);
	}

	private record Stages(int maxTarget, double seconds, boolean valid) {
	}

	private static Stages stages(JsonNode def, List<String> errors) {
		JsonNode stages = def.get("stages");
		if (stages == null || !stages.isArray() || stages.isEmpty()) {
			errors.add("$.stages is required and must be a non-empty array of {duration, target}");
			return new Stages(0, 0, false);
		}
		int before = errors.size();
		int max = 0;
		double seconds = 0;
		for (int i = 0; i < stages.size(); i++) {
			JsonNode stage = stages.get(i);
			String path = "$.stages[" + i + "]";
			if (!stage.isObject()) {
				errors.add(path + " must be an object with duration and target");
				continue;
			}
			Double d = requireDuration(stage, "duration", path, errors);
			Integer target = requireInt(stage, "target", 0, path, errors);
			seconds += d == null ? 0 : d;
			max = Math.max(max, target == null ? 0 : target);
		}
		return new Stages(max, seconds, errors.size() == before);
	}

	private static int arrivalRateVus(JsonNode def, List<String> errors) {
		Integer pre = requireInt(def, "preAllocatedVUs", 1, "$", errors);
		Integer max = optInt(def, "maxVUs", 1, "$", errors);
		if (pre != null && max != null && max < pre) {
			errors.add("$.maxVUs must be >= preAllocatedVUs");
		}
		return max != null ? max : pre == null ? 0 : pre;
	}

	private static void validateTenantDistribution(JsonNode dist, List<String> errors) {
		if (dist == null || dist.isNull()) {
			return;
		}
		if (!dist.isObject() || dist.isEmpty()) {
			errors.add("$.tenantDistribution must be a non-empty object of tenant key to percentage");
			return;
		}
		int sum = 0;
		for (Map.Entry<String, JsonNode> e : dist.properties()) {
			JsonNode v = e.getValue();
			if (!v.isIntegralNumber() || v.intValue() < 0) {
				errors.add("$.tenantDistribution." + e.getKey() + " must be a non-negative integer percentage");
			}
			else {
				sum += v.intValue();
			}
		}
		if (sum != 100) {
			errors.add("$.tenantDistribution percentages must add up to 100 (got " + sum + ")");
		}
	}
}
