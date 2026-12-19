package com.iyensoft.loadtest.controlplane.definition;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.DataFormatException;

import org.HdrHistogram.DoubleHistogram;

import com.iyensoft.loadtest.controlplane.domain.RunMetric;

import tools.jackson.databind.JsonNode;

/**
 * Merges the mergeable results ("partials") of every worker of a run into run-level metrics in scope {@code run} (or
 * {@code run/step:<name>}, {@code run/tenant:<key>}). A partial is {@code {durationSeconds, metrics: [{metricKey, scope, type, ...}]}}:
 *
 * <pre>
 * trend    {count, sum, min, max, histogram}  base64 compressed HdrHistogram DoubleHistogram
 * counter  {sum}
 * rate     {passes, total}
 * gauge    {max, last}
 * </pre>
 *
 * Trends: count, avg, min and max are exact; med, p90, p95 and p99 come from the merged histogram, accurate to its
 * precision (3 significant digits, about 0.1%). Counters: count is the sum, rate the sum of each worker's
 * count / duration. Rates: passes / total over all workers. Gauges: value is the sum of each worker's last value and
 * max the sum of each worker's peak (an upper bound of the run's peak, since peaks need not coincide).
 */
public final class PartialMerger {

	/** Largest accepted encoded histogram (base64 characters). */
	public static final int MAX_HISTOGRAM_CHARS = 1_500_000;
	public static final int MAX_METRICS = 2_000;
	private static final Set<String> TYPES = Set.of("trend", "counter", "rate", "gauge");

	private PartialMerger() {
	}

	/** Structural problems of one partial; empty if it can be stored. */
	public static List<String> validate(JsonNode partial) {
		List<String> errors = new ArrayList<>();
		if (partial == null || !partial.isObject()) {
			errors.add("body must be a JSON object {durationSeconds, metrics}");
			return errors;
		}
		JsonNode duration = partial.path("durationSeconds");
		if (!duration.isNumber() || !(duration.asDouble() >= 0) || !Double.isFinite(duration.asDouble())) {
			errors.add("durationSeconds must be a non-negative number");
		}
		JsonNode metrics = partial.path("metrics");
		if (!metrics.isArray()) {
			errors.add("metrics must be an array");
			return errors;
		}
		if (metrics.size() > MAX_METRICS) {
			errors.add("at most " + MAX_METRICS + " metrics per partial");
			return errors;
		}
		for (int i = 0; i < metrics.size(); i++) {
			JsonNode m = metrics.get(i);
			String at = "metrics[" + i + "]";
			if (!m.isObject()) {
				errors.add(at + " must be an object");
				continue;
			}
			if (m.path("metricKey").asString("").isBlank()) {
				errors.add(at + ".metricKey is required");
			}
			JsonNode scope = m.path("scope");
			if (!scope.isMissingNode() && !scope.isNull()
					&& (!scope.isString() || !(scope.asString().startsWith("step:") || scope.asString().startsWith("tenant:"))
							|| scope.asString().length() > 190)) {
				errors.add(at + ".scope must be null, step:<name> or tenant:<key> (max 190 characters)");
			}
			String type = m.path("type").asString("");
			if (!TYPES.contains(type)) {
				errors.add(at + ".type must be one of " + TYPES);
				continue;
			}
			switch (type) {
				case "trend" -> {
					requireNumbers(m, at, errors, "count", "sum");
					if (m.path("count").asLong(0) > 0) {
						requireNumbers(m, at, errors, "min", "max");
						String h = m.path("histogram").asString("");
						if (h.isEmpty() || h.length() > MAX_HISTOGRAM_CHARS) {
							errors.add(at + ".histogram is required (max " + MAX_HISTOGRAM_CHARS + " characters)");
						}
						else if (decode(h) == null) {
							errors.add(at + ".histogram is not a compressed HdrHistogram DoubleHistogram");
						}
					}
				}
				case "counter" -> requireNumbers(m, at, errors, "sum");
				case "rate" -> {
					requireNumbers(m, at, errors, "passes", "total");
					if (m.path("passes").asDouble() > m.path("total").asDouble()) {
						errors.add(at + ".passes cannot exceed total");
					}
				}
				default -> requireNumbers(m, at, errors, "max", "last");
			}
		}
		return errors;
	}

	private static void requireNumbers(JsonNode m, String at, List<String> errors, String... fields) {
		for (String f : fields) {
			JsonNode v = m.path(f);
			if (!v.isNumber() || !Double.isFinite(v.asDouble())) {
				errors.add(at + "." + f + " must be a finite number");
			}
		}
	}

	private record Key(String metric, String scope) {
	}

	private static final class Merged {
		final String type;
		DoubleHistogram histogram;
		double count;
		double sum;
		double min = Double.POSITIVE_INFINITY;
		double max = Double.NEGATIVE_INFINITY;
		double passes;
		double rate;
		boolean rateKnown;
		double last;

		Merged(String type) {
			this.type = type;
		}
	}

	/** Run-level metrics of every metric with a definition; partials must have passed {@link #validate}. */
	public static List<RunMetric> merge(List<JsonNode> partials, Set<String> knownMetricKeys) {
		Map<Key, Merged> merged = new LinkedHashMap<>();
		for (JsonNode partial : partials) {
			double duration = partial.path("durationSeconds").asDouble(0);
			for (JsonNode m : partial.path("metrics")) {
				String metric = m.path("metricKey").asString();
				if (!knownMetricKeys.contains(metric)) {
					continue;
				}
				JsonNode s = m.path("scope");
				String scope = s.isString() ? "run/" + s.asString() : "run";
				String type = m.path("type").asString();
				Merged target = merged.computeIfAbsent(new Key(metric, scope), k -> new Merged(type));
				if (!target.type.equals(type)) {
					continue;
				}
				add(target, m, duration);
			}
		}
		List<RunMetric> out = new ArrayList<>();
		for (Map.Entry<Key, Merged> e : merged.entrySet()) {
			String metric = e.getKey().metric();
			String scope = e.getKey().scope();
			Merged v = e.getValue();
			switch (v.type) {
				case "trend" -> {
					out.add(new RunMetric(metric, scope, "count", v.count));
					if (v.count > 0 && v.histogram != null) {
						out.add(new RunMetric(metric, scope, "avg", v.sum / v.count));
						out.add(new RunMetric(metric, scope, "min", v.min));
						out.add(new RunMetric(metric, scope, "med", clamp(v, v.histogram.getValueAtPercentile(50))));
						out.add(new RunMetric(metric, scope, "p90", clamp(v, v.histogram.getValueAtPercentile(90))));
						out.add(new RunMetric(metric, scope, "p95", clamp(v, v.histogram.getValueAtPercentile(95))));
						out.add(new RunMetric(metric, scope, "p99", clamp(v, v.histogram.getValueAtPercentile(99))));
						out.add(new RunMetric(metric, scope, "max", v.max));
					}
				}
				case "counter" -> {
					out.add(new RunMetric(metric, scope, "count", v.sum));
					if (v.rateKnown) {
						out.add(new RunMetric(metric, scope, "rate", v.rate));
					}
				}
				case "rate" -> {
					out.add(new RunMetric(metric, scope, "count", v.count));
					if (v.count > 0) {
						out.add(new RunMetric(metric, scope, "rate", v.passes / v.count));
					}
				}
				default -> {
					out.add(new RunMetric(metric, scope, "value", v.last));
					out.add(new RunMetric(metric, scope, "max", v.max));
				}
			}
		}
		return out;
	}

	private static void add(Merged target, JsonNode m, double duration) {
		switch (target.type) {
			case "trend" -> {
				long count = m.path("count").asLong(0);
				if (count <= 0) {
					return;
				}
				DoubleHistogram h = decode(m.path("histogram").asString(""));
				if (h == null) {
					return;
				}
				if (target.histogram == null) {
					target.histogram = h;
				}
				else {
					target.histogram.add(h);
				}
				target.count += count;
				target.sum += m.path("sum").asDouble();
				target.min = Math.min(target.min, m.path("min").asDouble());
				target.max = Math.max(target.max, m.path("max").asDouble());
			}
			case "counter" -> {
				double sum = m.path("sum").asDouble();
				target.sum += sum;
				if (duration > 0) {
					target.rate += sum / duration;
					target.rateKnown = true;
				}
			}
			case "rate" -> {
				target.passes += m.path("passes").asDouble();
				target.count += m.path("total").asDouble();
			}
			default -> {
				target.last = (target.max == Double.NEGATIVE_INFINITY ? 0 : target.last) + m.path("last").asDouble();
				target.max = (target.max == Double.NEGATIVE_INFINITY ? 0 : target.max) + m.path("max").asDouble();
			}
		}
	}

	/** A histogram value is the highest equivalent value of its bucket; it never lies outside the exact range. */
	private static double clamp(Merged v, double value) {
		return Math.max(v.min, Math.min(v.max, value));
	}

	static DoubleHistogram decode(String base64) {
		try {
			return DoubleHistogram.decodeFromCompressedByteBuffer(ByteBuffer.wrap(Base64.getDecoder().decode(base64)),
					2);
		}
		catch (DataFormatException | RuntimeException e) {
			return null;
		}
	}
}
