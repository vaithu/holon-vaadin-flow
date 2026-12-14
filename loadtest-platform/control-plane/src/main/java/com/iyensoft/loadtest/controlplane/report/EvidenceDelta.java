package com.iyensoft.loadtest.controlplane.report;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * Reads the before/after evidence snapshots. Counters in the evidence are cumulative since application start, so
 * activity during the run is the difference of the two snapshots.
 */
public final class EvidenceDelta {

	private final JsonNode before;
	private final JsonNode after;

	public EvidenceDelta(JsonNode before, JsonNode after) {
		this.before = before;
		this.after = after;
	}

	public boolean hasAfter() {
		return after != null && after.isObject();
	}

	public boolean hasBoth() {
		return hasAfter() && before != null && before.isObject();
	}

	/** The value at a dotted path (e.g. {@code jvm.gcTimeMillis}) of the after snapshot, or {@code null}. */
	public Double after(String path) {
		return number(after, path);
	}

	public Double before(String path) {
		return number(before, path);
	}

	/**
	 * After minus before, or {@code null} if either is missing. A negative difference means the counter was reset
	 * (application restart) during the run; the after value is then the best available lower bound.
	 */
	public Double delta(String path) {
		Double a = after(path);
		Double b = before(path);
		if (a == null || b == null) {
			return null;
		}
		return a >= b ? a - b : a;
	}

	public JsonNode afterNode(String path) {
		return node(after, path);
	}

	/** One SQL statement's activity during the run. */
	public record StatementDelta(String id, String statement, long calls, double totalMillis, long rows,
			double meanMillis, Double maxMillisSinceReset, boolean beforeUnknown) {
	}

	/**
	 * Statements of {@code database.topStatements} that executed during the run, by total time descending. A
	 * statement missing from the before snapshot (outside its top N) is counted from zero and flagged
	 * {@code beforeUnknown}, so its numbers are an upper bound.
	 */
	public List<StatementDelta> statements() {
		JsonNode afterList = afterNode("database.topStatements");
		if (afterList == null || !afterList.isArray()) {
			return List.of();
		}
		Map<String, JsonNode> previous = new HashMap<>();
		JsonNode beforeList = node(before, "database.topStatements");
		if (beforeList != null && beforeList.isArray()) {
			for (JsonNode s : beforeList) {
				previous.put(s.path("id").asString(""), s);
			}
		}
		List<StatementDelta> result = new ArrayList<>();
		for (JsonNode s : afterList) {
			String id = s.path("id").asString("");
			JsonNode b = previous.get(id);
			long calls = s.path("calls").asLong();
			double total = s.path("totalMillis").asDouble();
			long rows = s.path("rows").asLong();
			boolean unknown = b == null;
			if (b != null && b.path("calls").asLong() <= calls) {
				calls -= b.path("calls").asLong();
				total -= b.path("totalMillis").asDouble();
				rows -= b.path("rows").asLong();
			}
			if (calls <= 0) {
				continue;
			}
			Double max = s.path("maxMillis").isNumber() ? s.path("maxMillis").asDouble() : null;
			result.add(new StatementDelta(id, s.path("statement").asString(""), calls, Math.max(0, total),
					Math.max(0, rows), Math.max(0, total) / calls, max, unknown));
		}
		result.sort(Comparator.comparingDouble(StatementDelta::totalMillis).reversed());
		return result;
	}

	/** One business operation's activity during the run (evidence section {@code services}). */
	public record ServiceDelta(String operation, long calls, long errors, double totalMillis) {

		public double meanMillis() {
			return calls == 0 ? 0 : totalMillis / calls;
		}
	}

	/**
	 * Operations of {@code services.operations} that were called during the run, by calls descending. Counters that
	 * went backwards (application restart) count from zero.
	 */
	public List<ServiceDelta> services() {
		JsonNode afterList = afterNode("services.operations");
		if (afterList == null || !afterList.isArray()) {
			return List.of();
		}
		Map<String, JsonNode> previous = new HashMap<>();
		JsonNode beforeList = node(before, "services.operations");
		if (beforeList != null && beforeList.isArray()) {
			for (JsonNode s : beforeList) {
				previous.put(s.path("operation").asString(""), s);
			}
		}
		List<ServiceDelta> result = new ArrayList<>();
		for (JsonNode s : afterList) {
			String op = s.path("operation").asString("");
			long calls = s.path("calls").asLong();
			long errors = s.path("errors").asLong();
			double total = s.path("totalMillis").asDouble();
			JsonNode b = previous.get(op);
			if (b != null && b.path("calls").asLong() <= calls) {
				calls -= b.path("calls").asLong();
				errors = Math.max(0, errors - b.path("errors").asLong());
				total = Math.max(0, total - b.path("totalMillis").asDouble());
			}
			if (calls > 0) {
				result.add(new ServiceDelta(op, calls, errors, total));
			}
		}
		result.sort(Comparator.comparingLong(ServiceDelta::calls).reversed());
		return result;
	}

	/**
	 * Application consistency checks of the after snapshot: every numeric entry of an {@code invariants} object
	 * directly under a top-level section, keyed {@code section/check}. Each value is the current violation count.
	 */
	public Map<String, Double> invariants() {
		Map<String, Double> result = new LinkedHashMap<>();
		if (!hasAfter()) {
			return result;
		}
		for (Map.Entry<String, JsonNode> section : after.properties()) {
			JsonNode checks = section.getValue().get("invariants");
			if (checks == null || !checks.isObject()) {
				continue;
			}
			for (Map.Entry<String, JsonNode> check : checks.properties()) {
				if (check.getValue().isNumber()) {
					result.put(section.getKey() + "/" + check.getKey(), check.getValue().asDouble());
				}
			}
		}
		return result;
	}

	private static Double number(JsonNode root, String path) {
		JsonNode n = node(root, path);
		return n != null && n.isNumber() ? n.asDouble() : null;
	}

	private static JsonNode node(JsonNode root, String path) {
		if (root == null) {
			return null;
		}
		JsonNode n = root;
		for (String part : path.split("\\.")) {
			n = n.get(part);
			if (n == null || n.isNull()) {
				return null;
			}
		}
		return n;
	}
}
