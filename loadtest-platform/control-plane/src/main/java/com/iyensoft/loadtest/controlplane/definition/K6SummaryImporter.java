package com.iyensoft.loadtest.controlplane.definition;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;

import tools.jackson.databind.JsonNode;

/**
 * Converts a k6 end-of-test summary into {@link RunMetric}s. Accepts both {@code k6 run --summary-export}
 * output ({@code metrics.<name>.{avg,p(95),...}}) and {@code handleSummary} data
 * ({@code metrics.<name>.values.{...}}). Only metrics with a {@code metric_definition} are kept; tagged
 * sub-metrics such as {@code http_req_duration{expected_response:true}} and unknown names are reported as ignored.
 */
public final class K6SummaryImporter {

	public record ImportResult(List<RunMetric> metrics, List<String> ignored) {
	}

	private static final Pattern PERCENTILE = Pattern.compile("p\\((\\d+(?:\\.\\d+)?)\\)");
	private static final Set<String> STORED_PERCENTILES = Set.of("90", "95", "99");

	private K6SummaryImporter() {
	}

	public static ImportResult toMetrics(JsonNode summary, Set<String> knownMetricKeys, String scope) {
		JsonNode metrics = summary == null ? null : summary.get("metrics");
		if (metrics == null || !metrics.isObject()) {
			throw new ValidationException("not a k6 summary: missing 'metrics' object");
		}
		List<RunMetric> out = new ArrayList<>();
		Set<String> ignored = new TreeSet<>();
		for (Map.Entry<String, JsonNode> e : metrics.properties()) {
			String name = e.getKey();
			if (!knownMetricKeys.contains(name)) {
				ignored.add(name);
				continue;
			}
			JsonNode m = e.getValue().has("values") ? e.getValue().get("values") : e.getValue();
			convert(name, m, scope, out);
		}
		return new ImportResult(out, List.copyOf(ignored));
	}

	private static void convert(String name, JsonNode m, String scope, List<RunMetric> out) {
		if (m.has("avg")) {
			add(out, name, scope, "avg", m.get("avg"));
			add(out, name, scope, "min", m.get("min"));
			add(out, name, scope, "med", m.get("med"));
			add(out, name, scope, "max", m.get("max"));
			for (Map.Entry<String, JsonNode> f : m.properties()) {
				Matcher p = PERCENTILE.matcher(f.getKey());
				if (p.matches() && STORED_PERCENTILES.contains(p.group(1))) {
					add(out, name, scope, "p" + p.group(1), f.getValue());
				}
			}
		}
		else if (m.has("passes")) {
			add(out, name, scope, "rate", m.has("rate") ? m.get("rate") : m.get("value"));
			out.add(new RunMetric(name, scope, "count",
					m.path("passes").asDouble(0) + m.path("fails").asDouble(0)));
		}
		else if (m.has("count")) {
			add(out, name, scope, "count", m.get("count"));
			add(out, name, scope, "rate", m.get("rate"));
		}
		else if (m.has("value")) {
			add(out, name, scope, "value", m.get("value"));
			add(out, name, scope, "min", m.get("min"));
			add(out, name, scope, "max", m.get("max"));
		}
	}

	private static void add(List<RunMetric> out, String name, String scope, String stat, JsonNode value) {
		if (value != null && value.isNumber() && Double.isFinite(value.doubleValue())) {
			out.add(new RunMetric(name, scope, stat, value.doubleValue()));
		}
	}
}
