package com.iyensoft.loadtest.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.iyensoft.loadtest.worker.core.MetricAccumulator;

import tools.jackson.databind.json.JsonMapper;

class K6SampleStreamTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	/** Lines as k6 v2.4 writes them with {@code --out json=-}. */
	private static final String STREAM = """

			         /\\      Grafana   /‾‾/
			     execution: local
			{"type":"Metric","data":{"name":"http_req_duration","type":"trend","contains":"time","thresholds":[],"submetrics":null},"metric":"http_req_duration"}
			{"metric":"http_req_duration","type":"Point","data":{"time":"2026-11-28T21:23:24.5337917-06:00","value":12.5,"tags":{"group":"","value":"999","scenario":"default"}}}
			{"metric":"http_req_duration","type":"Point","data":{"time":"2026-11-28T21:23:24.6-06:00","value":7.5,"tags":{}}}
			{"type":"Metric","data":{"name":"http_reqs","type":"counter","contains":"default","thresholds":[],"submetrics":null},"metric":"http_reqs"}
			{"metric":"http_reqs","type":"Point","data":{"time":"2026-11-28T21:23:24.6-06:00","value":1,"tags":{}}}
			{"metric":"http_reqs","type":"Point","data":{"tags":{"value":"5"},"value":1,"time":"2026-11-28T21:23:24.6-06:00"}}
			{"type":"Metric","data":{"name":"http_req_blocked","type":"trend","contains":"time","thresholds":[],"submetrics":null},"metric":"http_req_blocked"}
			{"metric":"http_req_blocked","type":"Point","data":{"time":"2026-11-28T21:23:24.6-06:00","value":3,"tags":{}}}
			{"type":"Metric","data":{"name":"dropped_iterations","type":"counter","contains":"default","thresholds":[],"submetrics":null},"metric":"dropped_iterations"}
			{"metric":"dropped_iterations","type":"Point","data":{"time":"2026-11-28T21:23:24.6-06:00","value":4,"tags":{}}}
			{"metric":"http_req_duration","type":"Point","data":{"time":"2026-11-28T2
			{"metric":"undeclared","type":"Point","data":{"time":"t","value":1}}
			     http_req_duration..: avg=10ms
			""";

	@Test
	void pointsFeedTheAccumulatorAndTextGoesToTheFile(@TempDir Path tmp) throws Exception {
		MetricAccumulator stats = new MetricAccumulator();
		K6SampleStream stream = new K6SampleStream(stats,
				Set.of("http_req_duration", "http_reqs", "dropped_iterations", "undeclared"), JSON);
		Path text = tmp.resolve("k6-stdout.txt");
		stream.start(new ByteArrayInputStream(STREAM.getBytes(StandardCharsets.UTF_8)), text);
		assertTrue(stream.await(10_000));

		assertEquals(2, stats.total("http_req_duration"));
		assertEquals(2, stats.total("http_reqs"), "a point in another field order is parsed the slow way");
		assertEquals(4, stats.total("dropped_iterations"));
		assertEquals(0, stats.total("http_req_blocked"), "points of metrics the platform does not store are skipped");
		assertEquals(5, stream.points());
		assertEquals(1, stream.parseErrors(), "a truncated line is counted, not fatal");
		String rest = Files.readString(text);
		assertTrue(rest.contains("execution: local"));
		assertTrue(rest.contains("http_req_duration..: avg=10ms"));
		assertFalse(rest.contains("\"type\":\"Point\""));

		var partial = stats.toPartial(JSON, 1);
		var trend = partial.path("metrics").valueStream()
				.filter(m -> "http_req_duration".equals(m.path("metricKey").asString())).findFirst().orElseThrow();
		assertEquals(20, trend.path("sum").asDouble());
		assertEquals(7.5, trend.path("min").asDouble());
		assertEquals(12.5, trend.path("max").asDouble());
	}

	@Test
	void withoutAnAllowListEveryDeclaredMetricIsKept() {
		MetricAccumulator stats = new MetricAccumulator();
		K6SampleStream stream = new K6SampleStream(stats, null, JSON);
		STREAM.lines().forEach(stream::accept);
		assertEquals(1, stats.total("http_req_blocked"));
	}

	@Test
	void tenantTaggedPointsAlsoFeedTheTenantScope() {
		MetricAccumulator stats = new MetricAccumulator();
		K6SampleStream stream = new K6SampleStream(stats, Set.of("http_req_duration"), JSON);
		stream.accept("""
				{"type":"Metric","data":{"name":"http_req_duration","type":"trend","contains":"time"},"metric":"http_req_duration"}""");
		stream.accept("""
				{"metric":"http_req_duration","type":"Point","data":{"time":"t","value":10,"tags":{"scenario":"edit--t1","tenant":"t1"}}}""");
		stream.accept("""
				{"metric":"http_req_duration","type":"Point","data":{"tags":{"tenant":"t2"},"value":30,"time":"t"}}""");
		stream.accept("""
				{"metric":"http_req_duration","type":"Point","data":{"time":"t","value":20,"tags":{"url":"x\\"tenant\\":\\"t9"}}}""");
		stream.accept("""
				{"metric":"http_req_duration","type":"Point","data":{"time":"t","value":5,"tags":{"tenant":"../bad"}}}""");

		assertEquals(4, stats.total("http_req_duration"));
		Map<String, Long> counts = new HashMap<>();
		stats.toPartial(JSON, 1).path("metrics").forEach(m -> counts.put(
				m.path("scope").isNull() ? "" : m.path("scope").asString(), m.path("count").asLong()));
		assertEquals(Map.of("", 4L, "tenant:t1", 1L, "tenant:t2", 1L), counts);
	}
}
