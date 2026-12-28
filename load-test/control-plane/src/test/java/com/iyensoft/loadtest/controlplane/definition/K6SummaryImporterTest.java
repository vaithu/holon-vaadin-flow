package com.iyensoft.loadtest.controlplane.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.controlplane.definition.K6SummaryImporter.ImportResult;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Uses a real {@code k6 --summary-export} file from the Phase 1 sample run (10 VUs). */
public class K6SummaryImporterTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final Set<String> KNOWN = Set.of("vus", "iterations", "http_req_duration", "http_req_failed",
			"http_reqs", "checks", "vaadin_uidl_duration", "vaadin_uidl_ok", "vaadin_ui_inits", "vaadin_logins",
			"business_outcome_ok");

	public static JsonNode fixture(String name) throws IOException {
		try (InputStream in = K6SummaryImporterTest.class.getResourceAsStream("/fixtures/" + name)) {
			return JSON.readTree(in);
		}
	}

	@Test
	void importsRealSummaryExport() throws IOException {
		ImportResult result = K6SummaryImporter.toMetrics(fixture("k6-summary-vu10.json"), KNOWN, "run");
		Map<String, Double> byKey = result.metrics().stream()
				.collect(Collectors.toMap(m -> m.metricKey() + "." + m.stat(), RunMetric::value));

		// Values copied from the fixture.
		assertEquals(21.005229259259252, byKey.get("http_req_duration.avg"));
		assertEquals(86.26991499999998, byKey.get("http_req_duration.p95"));
		assertEquals(374.0985179999997, byKey.get("http_req_duration.p99"));
		assertEquals(742.0529, byKey.get("http_req_duration.max"));
		assertEquals(0.0, byKey.get("http_req_failed.rate"));
		assertEquals(810.0, byKey.get("http_req_failed.count"));
		assertTrue(byKey.containsKey("http_reqs.count"));
		assertTrue(byKey.containsKey("vaadin_uidl_duration.p90"));
		assertTrue(result.metrics().stream().allMatch(m -> m.scope().equals("run")));

		assertTrue(result.ignored().contains("http_req_duration{expected_response:true}"), result.ignored().toString());
		assertTrue(result.ignored().contains("data_received"));
		assertTrue(result.metrics().stream().noneMatch(m -> m.metricKey().contains("{")));
	}

	@Test
	void importsHandleSummaryValuesFormat() {
		JsonNode summary = JSON.readTree("""
				{"metrics":{"http_req_duration":{"type":"trend","values":{"avg":10,"min":1,"med":8,"max":90,
				 "p(90)":40,"p(95)":60,"p(99.9)":88}},
				 "checks":{"type":"rate","values":{"rate":0.99,"passes":99,"fails":1}},
				 "vus":{"type":"gauge","values":{"value":5,"min":1,"max":10}}}}""");
		ImportResult result = K6SummaryImporter.toMetrics(summary, KNOWN, "scenario:edit");
		Map<String, Double> byKey = result.metrics().stream()
				.collect(Collectors.toMap(m -> m.metricKey() + "." + m.stat(), RunMetric::value));
		assertEquals(60.0, byKey.get("http_req_duration.p95"));
		assertNull(byKey.get("http_req_duration.p99.9"));
		assertEquals(0.99, byKey.get("checks.rate"));
		assertEquals(100.0, byKey.get("checks.count"));
		assertEquals(10.0, byKey.get("vus.max"));
	}

	@Test
	void rejectsNonSummary() {
		assertThrows(ValidationException.class,
				() -> K6SummaryImporter.toMetrics(JSON.readTree("{\"root_group\":{}}"), KNOWN, "run"));
	}
}
