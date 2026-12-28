package com.iyensoft.loadtest.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.playwright.PageProbe;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class MetricsTest {

	@Test
	void percentilesInterpolateLikeK6() {
		double[] sorted = { 10, 20, 30, 40, 50, 60, 70, 80, 90, 100 };
		assertEquals(55, Metrics.percentile(sorted, 0.5), 1e-9);
		assertEquals(91, Metrics.percentile(sorted, 0.9), 1e-9);
		assertEquals(95.5, Metrics.percentile(sorted, 0.95), 1e-9);
		assertEquals(7, Metrics.percentile(new double[] { 7 }, 0.99), 1e-9);
	}

	@Test
	void aggregatesIterationsProbesAndSteps() {
		Metrics m = new Metrics("worker:b1");
		PageProbe.Snapshot probe = new PageProbe.Snapshot(List.of(12.0), List.of(80.0), List.of(120.0), List.of(90.0),
				List.of(300.0, 500.0), List.of(5.0, 15.0), OptionalDouble.of(2e6), 1, 0, 2, List.of());
		m.iteration(2_000_000_000L, true, probe);
		m.iteration(4_000_000_000L, false, null);
		m.step("Save", 150_000_000L);

		assertEquals(0.5, m.stat(Metrics.WORKFLOW_OK, "worker:b1", "rate").getAsDouble());
		assertEquals(2, m.stat(Metrics.ITERATIONS, "worker:b1", "count").getAsDouble());
		assertEquals(3000, m.stat(Metrics.ITERATION_DURATION, "worker:b1", "avg").getAsDouble(), 1e-9);
		assertEquals(500, m.stat(Metrics.LCP, "worker:b1", "max").getAsDouble());
		assertEquals(2, m.stat(Metrics.FAILED_REQUESTS, "worker:b1", "count").getAsDouble());
		assertEquals(150, m.stat(Metrics.STEP_DURATION, "worker:b1/step:Save", "p95").getAsDouble(), 1e-9);
		assertTrue(m.stat(Metrics.FCP, "worker:b1/step:Save", "p95").isEmpty());

		JsonNode json = m.toJson(JsonMapper.builder().build());
		Set<String> keys = new java.util.HashSet<>();
		json.forEach(n -> keys.add(n.path("metricKey").asString() + "|" + n.path("scope").asString() + "|"
				+ n.path("stat").asString()));
		assertTrue(keys.contains("browser_workflow_ok|worker:b1|rate"), keys.toString());
		assertTrue(keys.contains("browser_step_duration|worker:b1/step:Save|p99"), keys.toString());
		assertTrue(keys.contains("browser_js_heap_used|worker:b1|max"), keys.toString());
		json.forEach(n -> assertTrue(Double.isFinite(n.path("value").asDouble())));
	}

	@Test
	void accumulatorUsesRunRelativeScopes() {
		Metrics m = new Metrics("worker:b1");
		m.iteration(2_000_000_000L, true, null);
		m.iteration(4_000_000_000L, false, null);
		m.step("Save", 150_000_000L);

		JsonNode partial = m.toAccumulator().toPartial(JsonMapper.builder().build(), 10);
		Set<String> keys = new java.util.HashSet<>();
		partial.path("metrics").forEach(n -> keys.add(n.path("metricKey").asString() + "|"
				+ (n.path("scope").isNull() ? "" : n.path("scope").asString()) + "|" + n.path("type").asString()));
		assertTrue(keys.contains("browser_workflow_ok||rate"), keys.toString());
		assertTrue(keys.contains("browser_iteration_duration||trend"), keys.toString());
		assertTrue(keys.contains("browser_step_duration|step:Save|trend"), keys.toString());
		assertTrue(keys.stream().noneMatch(k -> k.contains("worker:")), keys.toString());
	}

	@Test
	void thresholdsUseTheWorkerScope() {
		Metrics m = new Metrics("worker:b1");
		for (int i = 0; i < 99; i++) {
			m.iteration(1_000_000L, true, null);
		}
		m.iteration(1_000_000L, false, null);
		BrowserPlan plan = new BrowserPlan("http://x", 1, 0, 0, 1, 10, 0, List.of(new BrowserPlan.ScenarioPlan("a",
				"v", 1, "a.jar", "a.A", java.util.Map.of(), List.of(),
				List.of(new BrowserPlan.Assertion(Metrics.ITERATION_DURATION, "p95", null, 0.5)), 0)));
		List<String> crossed = BrowserEngine.crossed(plan, m);
		assertEquals(1, crossed.size(), crossed.toString());
		assertTrue(crossed.getFirst().startsWith("browser_iteration_duration.p95 <= 0.5"), crossed.toString());
	}

	@Test
	void errorSamplesAreRedactedTrimmedAndDistinct() {
		BrowserEngine.RunState state = new BrowserEngine.RunState(1, Set.of("s3cret-pw"));
		state.error("fill failed for s3cret-pw\nCall log:\n  - waiting for locator");
		state.error("fill failed for s3cret-pw\nCall log:\n  - other");
		state.error("x".repeat(1000));
		assertEquals(List.of("fill failed for ***", "x".repeat(BrowserEngine.MAX_ERROR_LENGTH) + "..."),
				state.errorSamples());
	}
}
