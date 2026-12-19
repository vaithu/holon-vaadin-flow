package com.iyensoft.loadtest.controlplane.definition;

import java.util.List;

import tools.jackson.databind.JsonNode;

/** Small typed accessors that collect errors instead of throwing, so one response lists every problem. */
final class JsonChecks {

	private JsonChecks() {
	}

	static String requireString(JsonNode parent, String field, String path, List<String> errors) {
		JsonNode n = parent.get(field);
		if (n == null || !n.isString() || n.stringValue().isBlank()) {
			errors.add(path + "." + field + " is required and must be a non-empty string");
			return null;
		}
		return n.stringValue();
	}

	static String optString(JsonNode parent, String field, String path, List<String> errors) {
		JsonNode n = parent.get(field);
		if (n == null || n.isNull()) {
			return null;
		}
		if (!n.isString()) {
			errors.add(path + "." + field + " must be a string");
			return null;
		}
		return n.stringValue();
	}

	static Integer requireInt(JsonNode parent, String field, int min, String path, List<String> errors) {
		Integer v = optInt(parent, field, min, path, errors);
		if (v == null && !parent.has(field)) {
			errors.add(path + "." + field + " is required");
		}
		return v;
	}

	static Integer optInt(JsonNode parent, String field, int min, String path, List<String> errors) {
		JsonNode n = parent.get(field);
		if (n == null || n.isNull()) {
			return null;
		}
		if (!n.isIntegralNumber() || !n.canConvertToInt() || n.intValue() < min) {
			errors.add(path + "." + field + " must be an integer >= " + min);
			return null;
		}
		return n.intValue();
	}

	/** Returns the duration in seconds, or null when absent or invalid. */
	static Double optDuration(JsonNode parent, String field, String path, List<String> errors) {
		JsonNode n = parent.get(field);
		if (n == null || n.isNull()) {
			return null;
		}
		if (!n.isString() || !K6Duration.isValid(n.stringValue())) {
			errors.add(path + "." + field + " must be a k6 duration such as 30s, 5m or 1h30m");
			return null;
		}
		return K6Duration.seconds(n.stringValue());
	}

	static Double requireDuration(JsonNode parent, String field, String path, List<String> errors) {
		if (!parent.has(field)) {
			errors.add(path + "." + field + " is required");
			return null;
		}
		return optDuration(parent, field, path, errors);
	}

	static void optThinkTime(JsonNode parent, String path, List<String> errors) {
		JsonNode tt = parent.get("thinkTime");
		if (tt == null || tt.isNull()) {
			return;
		}
		if (!tt.isObject()) {
			errors.add(path + ".thinkTime must be an object with actionMs and/or pageMs");
			return;
		}
		optInt(tt, "actionMs", 0, path + ".thinkTime", errors);
		optInt(tt, "pageMs", 0, path + ".thinkTime", errors);
	}
}
