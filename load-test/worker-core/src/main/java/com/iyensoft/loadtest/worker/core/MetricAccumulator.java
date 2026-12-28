package com.iyensoft.loadtest.worker.core;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.HdrHistogram.DoubleHistogram;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Mergeable per-worker results ("partials"). Trends keep an HdrHistogram (3 significant digits, so percentiles are
 * within about 0.1% of the exact value) plus the exact count, sum, min and max; counters keep their sum, rates their
 * passes and total, gauges their peak and last value. The control plane merges the partials of all workers of a run
 * into run-level metrics, so a run's p95 is computed over every sample rather than averaged from per-worker p95s.
 * <p>
 * Payload: {@code {durationSeconds, metrics: [{metricKey, scope, type, ...}]}} where {@code scope} is {@code null}
 * for the whole share, {@code step:<name>} or {@code tenant:<key>}. Thread-safe.
 * </p>
 */
public final class MetricAccumulator {

	public static final int SIGNIFICANT_DIGITS = 3;

	public enum Kind {
		TREND, COUNTER, RATE, GAUGE;

		/** k6's metric type names: trend, counter, rate, gauge. */
		public static Kind of(String type) {
			return type == null ? null : switch (type.toLowerCase(Locale.ROOT)) {
				case "trend" -> TREND;
				case "counter" -> COUNTER;
				case "rate" -> RATE;
				case "gauge" -> GAUGE;
				default -> null;
			};
		}
	}

	private record Key(String metric, String scope) {
	}

	private static final class Series {
		final Kind kind;
		DoubleHistogram histogram;
		long count;
		double sum;
		double min = Double.POSITIVE_INFINITY;
		double max = Double.NEGATIVE_INFINITY;
		long passes;
		double last;

		Series(Kind kind) {
			this.kind = kind;
			if (kind == Kind.TREND) {
				histogram = new DoubleHistogram(SIGNIFICANT_DIGITS);
			}
		}
	}

	private final Map<String, Kind> declared = new LinkedHashMap<>();
	private final Map<Key, Series> series = new LinkedHashMap<>();

	public synchronized void declare(String metric, Kind kind) {
		if (metric != null && kind != null) {
			declared.putIfAbsent(metric, kind);
		}
	}

	public synchronized Kind kind(String metric) {
		return declared.get(metric);
	}

	/** Adds a sample to a declared metric; samples of undeclared metrics are ignored. */
	public synchronized boolean add(String metric, String scope, double value) {
		Kind kind = declared.get(metric);
		if (kind == null || !Double.isFinite(value)) {
			return false;
		}
		Series s = series(metric, scope, kind);
		switch (kind) {
			case TREND -> {
				if (value < 0) {
					return false;
				}
				s.histogram.recordValue(value);
				s.count++;
				s.sum += value;
				s.min = Math.min(s.min, value);
				s.max = Math.max(s.max, value);
			}
			case COUNTER -> s.sum += value;
			case RATE -> {
				s.count++;
				if (value != 0) {
					s.passes++;
				}
			}
			case GAUGE -> {
				s.last = value;
				s.max = Math.max(s.max, value);
			}
		}
		return true;
	}

	public void trend(String metric, String scope, double value) {
		declare(metric, Kind.TREND);
		add(metric, scope, value);
	}

	public void counter(String metric, String scope, double value) {
		declare(metric, Kind.COUNTER);
		add(metric, scope, value);
	}

	public void rate(String metric, String scope, boolean pass) {
		declare(metric, Kind.RATE);
		add(metric, scope, pass ? 1 : 0);
	}

	public void gauge(String metric, String scope, double value) {
		declare(metric, Kind.GAUGE);
		add(metric, scope, value);
	}

	/** Counter sum, rate total, trend count, or gauge last value of the base scope; 0 if nothing was recorded. */
	public synchronized double total(String metric) {
		Series s = series.get(new Key(metric, null));
		if (s == null) {
			return 0;
		}
		return switch (s.kind) {
			case COUNTER -> s.sum;
			case RATE, TREND -> s.count;
			case GAUGE -> s.last;
		};
	}

	/** Peak of a gauge in the base scope, or 0. */
	public synchronized double peak(String metric) {
		Series s = series.get(new Key(metric, null));
		return s == null || s.kind != Kind.GAUGE || s.max == Double.NEGATIVE_INFINITY ? 0 : s.max;
	}

	public synchronized boolean isEmpty() {
		return series.isEmpty();
	}

	public synchronized ObjectNode toPartial(JsonMapper json, double durationSeconds) {
		ObjectNode out = json.createObjectNode().put("durationSeconds", durationSeconds);
		ArrayNode metrics = out.putArray("metrics");
		for (Map.Entry<Key, Series> e : series.entrySet()) {
			Series s = e.getValue();
			ObjectNode m = metrics.addObject().put("metricKey", e.getKey().metric()).put("scope", e.getKey().scope())
					.put("type", s.kind.name().toLowerCase(Locale.ROOT));
			switch (s.kind) {
				case TREND -> {
					m.put("count", s.count).put("sum", s.sum);
					if (s.count > 0) {
						m.put("min", s.min).put("max", s.max).put("histogram", encode(s.histogram));
					}
				}
				case COUNTER -> m.put("sum", s.sum);
				case RATE -> m.put("passes", s.passes).put("total", s.count);
				case GAUGE -> m.put("max", s.max == Double.NEGATIVE_INFINITY ? 0 : s.max).put("last", s.last);
			}
		}
		return out;
	}

	public static String encode(DoubleHistogram histogram) {
		ByteBuffer buffer = ByteBuffer.allocate(histogram.getNeededByteBufferCapacity());
		int length = histogram.encodeIntoCompressedByteBuffer(buffer, java.util.zip.Deflater.BEST_COMPRESSION);
		return Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(buffer.array(), length));
	}

	private Series series(String metric, String scope, Kind kind) {
		return series.computeIfAbsent(new Key(metric, scope), k -> new Series(kind));
	}
}
