package com.iyensoft.loadtest.worker.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.util.Base64;

import org.HdrHistogram.DoubleHistogram;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class MetricAccumulatorTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	@Test
	void undeclaredMetricsAreIgnoredAndKindsFollowK6Types() {
		MetricAccumulator a = new MetricAccumulator();
		assertFalse(a.add("http_req_duration", null, 12));
		a.declare("http_req_duration", MetricAccumulator.Kind.of("trend"));
		a.declare("http_reqs", MetricAccumulator.Kind.of("counter"));
		a.declare("http_req_failed", MetricAccumulator.Kind.of("rate"));
		a.declare("vus", MetricAccumulator.Kind.of("gauge"));
		assertEquals(null, MetricAccumulator.Kind.of("histogram"));
		assertTrue(a.add("http_req_duration", null, 12));
		assertFalse(a.add("http_req_duration", null, -1), "negative durations are skipped");
		assertFalse(a.add("http_req_duration", null, Double.NaN));
		a.add("http_reqs", null, 1);
		a.add("http_reqs", null, 1);
		a.add("http_req_failed", null, 0);
		a.add("http_req_failed", null, 1);
		a.add("vus", null, 5);
		a.add("vus", null, 3);
		assertEquals(2, a.total("http_reqs"));
		assertEquals(2, a.total("http_req_failed"));
		assertEquals(3, a.total("vus"));
		assertEquals(5, a.peak("vus"));
	}

	@Test
	void partialCarriesExactAggregatesAndADecodableHistogram() throws Exception {
		MetricAccumulator a = new MetricAccumulator();
		for (int i = 0; i <= 1000; i++) {
			a.trend("http_req_duration", null, i);
		}
		a.trend("browser_step_duration", "step:Save", 0.25);
		a.counter("http_reqs", null, 7);
		a.rate("checks", null, true);
		a.rate("checks", null, false);
		a.gauge("vus", null, 10);
		a.gauge("vus", null, 0);

		JsonNode partial = a.toPartial(JSON, 60.5);
		assertEquals(60.5, partial.path("durationSeconds").asDouble());
		JsonNode trend = find(partial, "http_req_duration", null);
		assertEquals("trend", trend.path("type").asString());
		assertEquals(1001, trend.path("count").asLong());
		assertEquals(500_500, trend.path("sum").asDouble());
		assertEquals(0, trend.path("min").asDouble());
		assertEquals(1000, trend.path("max").asDouble());
		DoubleHistogram h = DoubleHistogram.decodeFromCompressedByteBuffer(
				ByteBuffer.wrap(Base64.getDecoder().decode(trend.path("histogram").asString())), 2);
		assertEquals(1001, h.getTotalCount());
		assertEquals(950, h.getValueAtPercentile(95), 950 * 0.001 + 1e-9);

		assertEquals(1, find(partial, "browser_step_duration", "step:Save").path("count").asLong());
		assertEquals(7, find(partial, "http_reqs", null).path("sum").asDouble());
		assertEquals(1, find(partial, "checks", null).path("passes").asLong());
		assertEquals(2, find(partial, "checks", null).path("total").asLong());
		assertEquals(10, find(partial, "vus", null).path("max").asDouble());
		assertEquals(0, find(partial, "vus", null).path("last").asDouble());
	}

	@Test
	void histogramsOfDifferentRangesMerge() {
		DoubleHistogram small = new DoubleHistogram(MetricAccumulator.SIGNIFICANT_DIGITS);
		small.recordValue(0.001);
		small.recordValue(0);
		DoubleHistogram large = new DoubleHistogram(MetricAccumulator.SIGNIFICANT_DIGITS);
		large.recordValue(60_000);
		small.add(large);
		assertEquals(3, small.getTotalCount());
		assertEquals(60_000, small.getMaxValue(), 60);
	}

	private static JsonNode find(JsonNode partial, String metric, String scope) {
		for (JsonNode m : partial.path("metrics")) {
			if (m.path("metricKey").asString().equals(metric)
					&& (scope == null ? m.path("scope").isNull() : scope.equals(m.path("scope").asString()))) {
				return m;
			}
		}
		throw new AssertionError(metric + " " + scope + " not in " + partial);
	}
}
