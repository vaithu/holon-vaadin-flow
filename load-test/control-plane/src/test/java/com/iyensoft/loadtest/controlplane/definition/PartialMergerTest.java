package com.iyensoft.loadtest.controlplane.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.Deflater;

import org.HdrHistogram.DoubleHistogram;
import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.controlplane.domain.RunMetric;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class PartialMergerTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final Set<String> KNOWN = Set.of("http_req_duration", "http_reqs", "checks", "vus",
			"browser_step_duration");

	@Test
	void trendsOfWorkersWithDifferentRangesMergeToExactAggregatesAndCloseQuantiles() {
		Random random = new Random(7);
		double[] fast = random.doubles(20_000, 1, 200).toArray();
		double[] slow = random.doubles(5_000, 2_000, 60_000).toArray();
		double[] tiny = random.doubles(1_000, 0.01, 0.5).toArray();

		List<RunMetric> merged = PartialMerger.merge(
				List.of(partial(60, trend("http_req_duration", null, fast)),
						partial(55, trend("http_req_duration", null, slow)),
						partial(58, trend("http_req_duration", null, tiny))),
				KNOWN);
		Map<String, Double> stats = byStat(merged, "http_req_duration", "run");

		double[] all = concat(fast, slow, tiny);
		Arrays.sort(all);
		assertEquals(all.length, stats.get("count"));
		assertEquals(Arrays.stream(all).average().orElseThrow(), stats.get("avg"), 1e-6);
		assertEquals(all[0], stats.get("min"));
		assertEquals(all[all.length - 1], stats.get("max"));
		for (var q : Map.of("med", 0.50, "p90", 0.90, "p95", 0.95, "p99", 0.99).entrySet()) {
			double exact = all[(int) Math.ceil(q.getValue() * all.length) - 1];
			assertEquals(exact, stats.get(q.getKey()), exact * 0.002, q.getKey());
		}
	}

	@Test
	void countersRatesAndGaugesMergeAcrossWorkers() {
		ObjectNode a = partial(60, counter("http_reqs", 600), rate("checks", 90, 100), gauge("vus", 10, 8));
		ObjectNode b = partial(30, counter("http_reqs", 600), rate("checks", 10, 100), gauge("vus", 20, 0));

		List<RunMetric> merged = PartialMerger.merge(List.of(a, b), KNOWN);
		assertEquals(Map.of("count", 1200.0, "rate", 30.0), byStat(merged, "http_reqs", "run"));
		assertEquals(Map.of("count", 200.0, "rate", 0.5), byStat(merged, "checks", "run"));
		assertEquals(Map.of("value", 8.0, "max", 30.0), byStat(merged, "vus", "run"));
	}

	@Test
	void stepScopesStayApartAndUnknownMetricsAreSkipped() {
		ObjectNode p = partial(10, trend("browser_step_duration", "step:Save", 100, 200),
				trend("browser_step_duration", null, 50), counter("custom_unknown", 3));

		List<RunMetric> merged = PartialMerger.merge(List.of(p), KNOWN);
		assertEquals(2, byStat(merged, "browser_step_duration", "run/step:Save").get("count"));
		assertEquals(1, byStat(merged, "browser_step_duration", "run").get("count"));
		assertTrue(merged.stream().noneMatch(m -> m.metricKey().equals("custom_unknown")));
	}

	@Test
	void tenantScopesMergeAcrossWorkers() {
		ObjectNode a = partial(10, trend("http_req_duration", "tenant:t1", 100, 200), trend("http_req_duration", null, 1));
		ObjectNode b = partial(10, trend("http_req_duration", "tenant:t1", 300));
		assertTrue(PartialMerger.validate(a).isEmpty());

		List<RunMetric> merged = PartialMerger.merge(List.of(a, b), KNOWN);
		assertEquals(3, byStat(merged, "http_req_duration", "run/tenant:t1").get("count"));
		assertEquals(200, byStat(merged, "http_req_duration", "run/tenant:t1").get("avg"), 1e-9);
	}

	@Test
	void validationRejectsMalformedPartials() {
		assertTrue(PartialMerger.validate(partial(10, trend("http_req_duration", null, 1, 2), counter("x", 1)))
				.isEmpty());
		assertFalse(PartialMerger.validate(JSON.createArrayNode()).isEmpty());

		ObjectNode bad = partial(-1, rate("checks", 5, 4), JSON.createObjectNode().put("metricKey", "m")
				.put("type", "trend").put("count", 3).put("sum", 6).put("min", 1).put("max", 3).put("histogram", "AAAA"));
		((ObjectNode) bad.path("metrics").get(0)).put("scope", "worker:x");
		List<String> errors = PartialMerger.validate(bad);
		assertTrue(errors.contains("durationSeconds must be a non-negative number"), errors.toString());
		assertTrue(errors.stream().anyMatch(e -> e.contains("passes cannot exceed total")), errors.toString());
		assertTrue(errors.stream().anyMatch(e -> e.contains("scope must be null, step:")), errors.toString());
		assertTrue(errors.stream().anyMatch(e -> e.contains("histogram is not")), errors.toString());
	}

	private static Map<String, Double> byStat(List<RunMetric> metrics, String key, String scope) {
		return metrics.stream().filter(m -> m.metricKey().equals(key) && m.scope().equals(scope))
				.collect(Collectors.toMap(RunMetric::stat, RunMetric::value));
	}

	private static double[] concat(double[]... parts) {
		return Arrays.stream(parts).flatMapToDouble(Arrays::stream).toArray();
	}

	private static ObjectNode partial(double duration, ObjectNode... metrics) {
		ObjectNode p = JSON.createObjectNode().put("durationSeconds", duration);
		ArrayNode list = p.putArray("metrics");
		Arrays.stream(metrics).forEach(list::add);
		return p;
	}

	private static ObjectNode metric(String key, String scope, String type) {
		return JSON.createObjectNode().put("metricKey", key).put("scope", scope).put("type", type);
	}

	private static ObjectNode trend(String key, String scope, double... values) {
		DoubleHistogram h = new DoubleHistogram(3);
		Arrays.stream(values).forEach(h::recordValue);
		ByteBuffer buffer = ByteBuffer.allocate(h.getNeededByteBufferCapacity());
		int length = h.encodeIntoCompressedByteBuffer(buffer, Deflater.BEST_COMPRESSION);
		return metric(key, scope, "trend").put("count", values.length).put("sum", Arrays.stream(values).sum())
				.put("min", Arrays.stream(values).min().orElseThrow())
				.put("max", Arrays.stream(values).max().orElseThrow())
				.put("histogram", Base64.getEncoder().encodeToString(Arrays.copyOf(buffer.array(), length)));
	}

	private static ObjectNode counter(String key, double sum) {
		return metric(key, null, "counter").put("sum", sum);
	}

	private static ObjectNode rate(String key, double passes, double total) {
		return metric(key, null, "rate").put("passes", passes).put("total", total);
	}

	private static ObjectNode gauge(String key, double max, double last) {
		return metric(key, null, "gauge").put("max", max).put("last", last);
	}
}
