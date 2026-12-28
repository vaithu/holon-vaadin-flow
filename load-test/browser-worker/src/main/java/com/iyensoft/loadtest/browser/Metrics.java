package com.iyensoft.loadtest.browser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import com.iyensoft.loadtest.playwright.PageProbe;
import com.iyensoft.loadtest.worker.core.MetricAccumulator;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/**
 * Thread-safe aggregation of what the browser users observe, reported as run metrics ({@code metricKey, scope,
 * stat, value}). Trends keep every sample so percentiles are exact; a browser worker produces a few thousand
 * samples per minute at most.
 */
public final class Metrics {

	enum Kind {
		TREND, COUNTER, RATE, GAUGE
	}

	public static final String ITERATIONS = "browser_iterations";
	public static final String WORKFLOW_OK = "browser_workflow_ok";
	public static final String ITERATION_DURATION = "browser_iteration_duration";
	public static final String STEP_DURATION = "browser_step_duration";
	public static final String TTFB = "browser_navigation_ttfb";
	public static final String DOM_CONTENT_LOADED = "browser_dom_content_loaded";
	public static final String LOAD = "browser_load";
	public static final String FCP = "browser_fcp";
	public static final String LCP = "browser_lcp";
	public static final String VAADIN_ROUNDTRIP = "browser_vaadin_roundtrip";
	public static final String JS_HEAP = "browser_js_heap_used";
	public static final String CONSOLE_ERRORS = "browser_console_errors";
	public static final String PAGE_ERRORS = "browser_page_errors";
	public static final String FAILED_REQUESTS = "browser_failed_requests";
	public static final String USERS = "browser_users";

	static final Map<String, Kind> KINDS = Map.ofEntries(Map.entry(ITERATIONS, Kind.COUNTER),
			Map.entry(WORKFLOW_OK, Kind.RATE), Map.entry(ITERATION_DURATION, Kind.TREND),
			Map.entry(STEP_DURATION, Kind.TREND), Map.entry(TTFB, Kind.TREND),
			Map.entry(DOM_CONTENT_LOADED, Kind.TREND), Map.entry(LOAD, Kind.TREND), Map.entry(FCP, Kind.TREND),
			Map.entry(LCP, Kind.TREND), Map.entry(VAADIN_ROUNDTRIP, Kind.TREND), Map.entry(JS_HEAP, Kind.TREND),
			Map.entry(CONSOLE_ERRORS, Kind.COUNTER), Map.entry(PAGE_ERRORS, Kind.COUNTER),
			Map.entry(FAILED_REQUESTS, Kind.COUNTER), Map.entry(USERS, Kind.GAUGE));

	private record Key(String metric, String scope) {
	}

	private static final class Series {
		final Kind kind;
		double[] samples = new double[64];
		int size;
		long count;
		long passes;
		double value;

		Series(Kind kind) {
			this.kind = kind;
		}

		void add(double sample) {
			if (size == samples.length) {
				samples = Arrays.copyOf(samples, size * 2);
			}
			samples[size++] = sample;
		}
	}

	private final Map<Key, Series> series = new LinkedHashMap<>();
	private final String scope;

	/** @param scope base scope of every metric, e.g. {@code worker:browser-1} */
	public Metrics(String scope) {
		this.scope = scope;
	}

	public String scope() {
		return scope;
	}

	public static String stepScope(String scope, String step) {
		String s = scope + "/step:" + step;
		return s.length() <= 200 ? s : s.substring(0, 200);
	}

	static String defaultStat(String metric) {
		return switch (KINDS.getOrDefault(metric, Kind.TREND)) {
			case RATE -> "rate";
			case COUNTER -> "count";
			case GAUGE -> "value";
			case TREND -> "p95";
		};
	}

	public synchronized void trend(String metric, String scope, double value) {
		series(metric, scope).add(value);
	}

	public synchronized void count(String metric, String scope, long n) {
		series(metric, scope).count += n;
	}

	public synchronized void rate(String metric, String scope, boolean pass) {
		Series s = series(metric, scope);
		s.count++;
		if (pass) {
			s.passes++;
		}
	}

	public synchronized void gauge(String metric, String scope, double value) {
		series(metric, scope).value = value;
	}

	/** Records one finished iteration and what the page probe saw during it. */
	public void iteration(long nanos, boolean ok, PageProbe.Snapshot probe) {
		count(ITERATIONS, scope, 1);
		rate(WORKFLOW_OK, scope, ok);
		trend(ITERATION_DURATION, scope, nanos / 1e6);
		if (probe == null) {
			return;
		}
		probe.ttfb().forEach(v -> trend(TTFB, scope, v));
		probe.domContentLoaded().forEach(v -> trend(DOM_CONTENT_LOADED, scope, v));
		probe.load().forEach(v -> trend(LOAD, scope, v));
		probe.fcp().forEach(v -> trend(FCP, scope, v));
		probe.lcp().forEach(v -> trend(LCP, scope, v));
		probe.vaadinRoundTrips().forEach(v -> trend(VAADIN_ROUNDTRIP, scope, v));
		probe.jsHeapUsed().ifPresent(v -> trend(JS_HEAP, scope, v));
		count(CONSOLE_ERRORS, scope, probe.consoleErrors());
		count(PAGE_ERRORS, scope, probe.pageErrors());
		count(FAILED_REQUESTS, scope, probe.failedRequests());
	}

	public void step(String name, long nanos) {
		trend(STEP_DURATION, stepScope(scope, name), nanos / 1e6);
	}

	/** One statistic, or empty if the metric has no samples in that scope. */
	public synchronized OptionalDouble stat(String metric, String scope, String stat) {
		Series s = series.get(new Key(metric, scope));
		if (s == null) {
			return OptionalDouble.empty();
		}
		return switch (s.kind) {
			case RATE -> switch (stat) {
				case "rate" -> s.count == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) s.passes / s.count);
				case "count" -> OptionalDouble.of(s.count);
				default -> OptionalDouble.empty();
			};
			case COUNTER -> "count".equals(stat) ? OptionalDouble.of(s.count) : OptionalDouble.empty();
			case GAUGE -> "value".equals(stat) ? OptionalDouble.of(s.value) : OptionalDouble.empty();
			case TREND -> trendStat(s, stat);
		};
	}

	/** Every series as run metrics. */
	public synchronized ArrayNode toJson(JsonMapper json) {
		ArrayNode out = json.createArrayNode();
		for (Map.Entry<Key, Series> e : series.entrySet()) {
			Key k = e.getKey();
			Series s = e.getValue();
			List<String> stats = switch (s.kind) {
				case RATE -> List.of("rate", "count");
				case COUNTER -> List.of("count");
				case GAUGE -> List.of("value");
				case TREND -> List.of("avg", "min", "med", "p90", "p95", "p99", "max", "count");
			};
			for (String stat : stats) {
				OptionalDouble v = stat(k.metric(), k.scope(), stat);
				if (v.isPresent()) {
					out.addObject().put("metricKey", k.metric()).put("scope", k.scope()).put("stat", stat)
							.put("value", v.getAsDouble());
				}
			}
		}
		return out;
	}

	/**
	 * Every series as mergeable results: the base scope becomes the whole share ({@code null}), step scopes become
	 * {@code step:<name>}.
	 */
	public synchronized MetricAccumulator toAccumulator() {
		MetricAccumulator out = new MetricAccumulator();
		String stepPrefix = scope + "/";
		for (Map.Entry<Key, Series> e : series.entrySet()) {
			String s = e.getKey().scope();
			String partialScope = s.equals(scope) ? null
					: s.startsWith(stepPrefix) ? s.substring(stepPrefix.length()) : null;
			if (partialScope == null && !s.equals(scope)) {
				continue;
			}
			String metric = e.getKey().metric();
			Series v = e.getValue();
			switch (v.kind) {
				case TREND -> {
					for (int i = 0; i < v.size; i++) {
						out.trend(metric, partialScope, v.samples[i]);
					}
				}
				case COUNTER -> out.counter(metric, partialScope, v.count);
				case RATE -> {
					for (long i = 0; i < v.count; i++) {
						out.rate(metric, partialScope, i < v.passes);
					}
				}
				case GAUGE -> out.gauge(metric, partialScope, v.value);
			}
		}
		return out;
	}

	/** Step scopes recorded so far, in first-seen order. */
	public synchronized List<String> stepScopes() {
		List<String> scopes = new ArrayList<>();
		series.keySet().stream().filter(k -> k.metric().equals(STEP_DURATION)).forEach(k -> scopes.add(k.scope()));
		return scopes;
	}

	private Series series(String metric, String scope) {
		Kind kind = KINDS.get(metric);
		if (kind == null) {
			throw new IllegalArgumentException("unknown browser metric " + metric);
		}
		return series.computeIfAbsent(new Key(metric, scope), k -> new Series(kind));
	}

	private static OptionalDouble trendStat(Series s, String stat) {
		if (s.size == 0) {
			return OptionalDouble.empty();
		}
		double[] sorted = Arrays.copyOf(s.samples, s.size);
		Arrays.sort(sorted);
		return switch (stat) {
			case "avg" -> OptionalDouble.of(Arrays.stream(sorted).average().orElse(0));
			case "min" -> OptionalDouble.of(sorted[0]);
			case "max" -> OptionalDouble.of(sorted[sorted.length - 1]);
			case "med" -> OptionalDouble.of(percentile(sorted, 0.50));
			case "p90" -> OptionalDouble.of(percentile(sorted, 0.90));
			case "p95" -> OptionalDouble.of(percentile(sorted, 0.95));
			case "p99" -> OptionalDouble.of(percentile(sorted, 0.99));
			case "count" -> OptionalDouble.of(sorted.length);
			default -> OptionalDouble.empty();
		};
	}

	/** Linear interpolation between the closest ranks, as k6 computes its percentiles. */
	static double percentile(double[] sorted, double q) {
		double pos = q * (sorted.length - 1);
		int lower = (int) Math.floor(pos);
		int upper = (int) Math.ceil(pos);
		return sorted[lower] + (sorted[upper] - sorted[lower]) * (pos - lower);
	}
}
