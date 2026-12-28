package com.iyensoft.loadtest.controlplane.report;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

import com.iyensoft.loadtest.controlplane.report.EvidenceDelta.StatementDelta;

import tools.jackson.databind.JsonNode;

/**
 * Historical comparison of a run against a baseline run. Values are compared metric by metric; a change counts as a
 * regression only when it is worse by more than the tolerance, and runs with a different load shape are flagged as
 * not directly comparable instead of being silently compared.
 */
public final class RunComparison {

	/** Absolute tolerance for share-of-total metrics (error rate, check rate): half a percentage point. */
	public static final double RATIO_TOLERANCE = 0.005;
	/** Latency changes below this many milliseconds are treated as noise. */
	public static final double MILLIS_NOISE_FLOOR = 1.0;

	public enum Verdict {
		BETTER, WORSE, UNCHANGED;

		public String value() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public record Row(String metric, String stat, String unit, boolean higherIsBetter, double baseline, double current,
			Double change, Verdict verdict, boolean regression) {
	}

	public record Result(BaselineRef baseline, boolean comparable, List<String> differences, List<Row> rows,
			int regressions, int improvements) {
	}

	public record BaselineRef(String runId, long runNumber, String label, String status, String finishedAt) {
	}

	private record Spec(String metric, String stat, String unit, boolean higherIsBetter) {
	}

	private static final List<Spec> METRICS = List.of(
			new Spec("http_req_duration", "avg", "ms", false), new Spec("http_req_duration", "med", "ms", false),
			new Spec("http_req_duration", "p95", "ms", false), new Spec("http_req_duration", "p99", "ms", false),
			new Spec("vaadin_uidl_duration", "p95", "ms", false), new Spec("vaadin_uidl_duration", "p99", "ms", false),
			new Spec("http_reqs", "rate", "per_s", true), new Spec("iterations", "rate", "per_s", true),
			new Spec("http_req_failed", "rate", "ratio", false), new Spec("checks", "rate", "ratio", true),
			new Spec("business_outcome_ok", "rate", "ratio", true), new Spec("vaadin_uidl_ok", "rate", "ratio", true),
			new Spec("browser_step_duration", "p95", "ms", false), new Spec("browser_lcp", "p95", "ms", false),
			new Spec("browser_navigation_ttfb", "p95", "ms", false),
			new Spec("browser_workflow_ok", "rate", "ratio", true));

	private RunComparison() {
	}

	public static Result compare(ReportData current, ReportData baseline, ReportOptions options) {
		MetricIndex c = current.index();
		MetricIndex b = baseline.index();
		List<Row> rows = new ArrayList<>();
		for (Spec s : METRICS) {
			Double cv = c.run(s.metric(), s.stat());
			Double bv = b.run(s.metric(), s.stat());
			if (cv != null && bv != null) {
				rows.add(row(s.metric(), s.stat(), s.unit(), s.higherIsBetter(), bv, cv, options));
			}
		}
		server(current, baseline, options, rows);
		tenants(c, b, options, rows);
		int regressions = (int) rows.stream().filter(Row::regression).count();
		int improvements = (int) rows.stream().filter(r -> r.verdict() == Verdict.BETTER).count();
		List<String> differences = differences(current.configuration(), baseline.configuration());
		var run = baseline.run();
		BaselineRef ref = new BaselineRef(run.id().toString(), run.runNumber(), run.label(), run.status().value(),
				run.finishedAt() == null ? null : run.finishedAt().toString());
		return new Result(ref, differences.isEmpty(), differences, List.copyOf(rows), regressions, improvements);
	}

	private static void server(ReportData current, ReportData baseline, ReportOptions options, List<Row> rows) {
		Double cg = gcOverhead(current);
		Double bg = gcOverhead(baseline);
		if (cg != null && bg != null) {
			rows.add(row("jvm_gc_overhead", "value", "ratio", false, bg, cg, options));
		}
		pair(rows, options, "session_heap_bytes", "bytes", current, baseline, "sessionMemory.heapPerSessionEstimateBytes");
		pair(rows, options, "session_serialized_bytes", "bytes", current, baseline, "sessionMemory.serializedMeanBytes");
		Double cd = dbMillisPerRequest(current);
		Double bd = dbMillisPerRequest(baseline);
		if (cd != null && bd != null) {
			rows.add(row("db_time_per_request", "value", "ms", false, bd, cd, options));
		}
	}

	/**
	 * Per-tenant latency for tenants present in both runs, named {@code tenant:<key>/<metric>}. Comparing a balanced
	 * baseline with a run where one tenant is much busier shows whether the quiet tenants were affected.
	 */
	private static void tenants(MetricIndex c, MetricIndex b, ReportOptions options, List<Row> rows) {
		for (String tenant : c.tenants()) {
			if (!b.tenants().contains(tenant)) {
				continue;
			}
			String scope = MetricIndex.tenantScope(tenant);
			for (String metric : List.of("http_req_duration", "vaadin_uidl_duration")) {
				Double cv = c.get(metric, scope, "p95");
				Double bv = b.get(metric, scope, "p95");
				if (cv != null && bv != null) {
					rows.add(row("tenant:" + tenant + "/" + metric, "p95", "ms", false, bv, cv, options));
				}
			}
			Double cv = c.get("business_outcome_ok", scope, "rate");
			Double bv = b.get("business_outcome_ok", scope, "rate");
			if (cv != null && bv != null) {
				rows.add(row("tenant:" + tenant + "/business_outcome_ok", "rate", "ratio", true, bv, cv, options));
			}
		}
	}

	private static void pair(List<Row> rows, ReportOptions options, String name, String unit, ReportData current,
			ReportData baseline, String path) {
		Double cv = current.evidence().after(path);
		Double bv = baseline.evidence().after(path);
		if (cv != null && bv != null) {
			rows.add(row(name, "value", unit, false, bv, cv, options));
		}
	}

	/** GC time as a share of the measured interval, or {@code null}. */
	public static Double gcOverhead(ReportData data) {
		Double gc = data.evidence().delta("jvm.gcTimeMillis");
		Duration d = data.measuredDuration();
		return gc == null || d == null || d.isZero() ? null : gc / d.toMillis();
	}

	/** Tracked SQL time during the run divided by the HTTP requests sent, or {@code null}. */
	public static Double dbMillisPerRequest(ReportData data) {
		if (!data.evidence().hasBoth()) {
			return null;
		}
		List<StatementDelta> statements = data.evidence().statements();
		Double requests = data.index().run("http_reqs", "count");
		if (statements.isEmpty() || requests == null || requests <= 0) {
			return null;
		}
		return statements.stream().mapToDouble(StatementDelta::totalMillis).sum() / requests;
	}

	static Row row(String metric, String stat, String unit, boolean higherIsBetter, double baseline, double current,
			ReportOptions options) {
		double diff = current - baseline;
		Double change = baseline == 0 ? null : diff / Math.abs(baseline);
		boolean improved = higherIsBetter ? diff > 0 : diff < 0;
		boolean significant;
		if ("ratio".equals(unit)) {
			significant = Math.abs(diff) > RATIO_TOLERANCE;
		} else if (change == null) {
			significant = Math.abs(diff) > ("ms".equals(unit) ? MILLIS_NOISE_FLOOR : 0);
		} else {
			significant = Math.abs(change) > options.regressionTolerance()
					&& !("ms".equals(unit) && Math.abs(diff) < MILLIS_NOISE_FLOOR);
		}
		Verdict verdict = !significant ? Verdict.UNCHANGED : improved ? Verdict.BETTER : Verdict.WORSE;
		return new Row(metric, stat, unit, higherIsBetter, baseline, current, change, verdict,
				verdict == Verdict.WORSE);
	}

	/** Load-shape differences that make throughput and latency not directly comparable. */
	static List<String> differences(JsonNode current, JsonNode baseline) {
		List<String> out = new ArrayList<>();
		if (current == null || baseline == null) {
			out.add("configuration snapshot missing");
			return out;
		}
		same(out, "environment", current.at("/environment/key"), baseline.at("/environment/key"));
		same(out, "workload executor", current.at("/workload/executor"), baseline.at("/workload/executor"));
		same(out, "peak virtual users", current.at("/workload/peakVus"), baseline.at("/workload/peakVus"));
		same(out, "duration (s)", current.at("/workload/durationSeconds"), baseline.at("/workload/durationSeconds"));
		same(out, "browser users", current.at("/workload/browserUsers"), baseline.at("/workload/browserUsers"));
		String ct = tenantDistribution(current);
		String bt = tenantDistribution(baseline);
		if (!ct.equals(bt)) {
			out.add("tenant distribution: baseline " + bt + ", this run " + ct);
		}
		String cs = scenarios(current);
		String bs = scenarios(baseline);
		if (!cs.equals(bs)) {
			out.add("scenarios: baseline " + bs + ", this run " + cs);
		}
		return out;
	}

	private static void same(List<String> out, String what, JsonNode c, JsonNode b) {
		String cv = c.isMissingNode() || c.isNull() ? "-" : c.asString();
		String bv = b.isMissingNode() || b.isNull() ? "-" : b.asString();
		if (!Objects.equals(cv, bv)) {
			out.add(what + ": baseline " + bv + ", this run " + cv);
		}
	}

	/** Tenant load shares, e.g. {@code [acme=70%, beta=30%]}, or {@code -} when the load was not split by tenant. */
	public static String tenantDistribution(JsonNode configuration) {
		TreeSet<String> set = new TreeSet<>();
		configuration.at("/workload/definition/tenantDistribution").properties()
				.forEach(e -> set.add(e.getKey() + "=" + e.getValue().asString() + "%"));
		return set.isEmpty() ? "-" : set.toString();
	}

	/** Scenario keys with version and weight, e.g. {@code [checkout v3 x1]}. */
	public static String scenarios(JsonNode configuration) {
		TreeSet<String> set = new TreeSet<>();
		for (JsonNode s : configuration.path("scenarios")) {
			set.add(s.path("key").asString() + " v" + s.path("version").asString() + " x" + s.path("weight").asString());
		}
		return set.toString();
	}
}
