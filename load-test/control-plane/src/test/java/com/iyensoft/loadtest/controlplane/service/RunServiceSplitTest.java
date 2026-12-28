package com.iyensoft.loadtest.controlplane.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.controlplane.domain.WorkerKind;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class RunServiceSplitTest {

	private static JsonNode config(String json) {
		return JsonMapper.builder().build().readTree(json);
	}

	@Test
	void k6GetsPeakVusAndBrowsersGetBrowserUsers() {
		JsonNode c = config("""
				{"workload":{"peakVus":9000,"browserUsers":40},
				 "scenarios":[{"engine":"k6","weight":3},{"engine":"k6","weight":1},{"engine":"playwright","weight":1}]}
				""");
		assertEquals(Map.of(WorkerKind.K6, 9000, WorkerKind.PLAYWRIGHT, 40), RunService.vusByEngine(c));
	}

	@Test
	void browserOnlyRunAllocatesNoK6() {
		JsonNode c = config("""
				{"workload":{"peakVus":500,"browserUsers":5},"scenarios":[{"engine":"playwright","weight":1}]}
				""");
		assertEquals(Map.of(WorkerKind.PLAYWRIGHT, 5), RunService.vusByEngine(c));
	}

	@Test
	void k6OnlyRunIgnoresBrowserUsers() {
		JsonNode c = config("""
				{"workload":{"peakVus":50},"scenarios":[{"engine":"k6","weight":3}]}
				""");
		assertEquals(Map.of(WorkerKind.K6, 50), RunService.vusByEngine(c));
	}
}