package com.iyensoft.loadtest.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.playwright.DataPartition;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class BrowserPlanTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static JsonNode assignment(String segment, int assigned, int engineVus, int index, int count) {
		return JSON.readTree("""
				{"runId":"00000000-0000-0000-0000-000000000001","runNumber":7,"assignedVus":%d,"engineVus":%d,
				 "executionSegment":"%s","workerIndex":%d,"workerCount":%d,
				 "configuration":{
				   "environment":{"baseUrl":"http://app:8080/","credentials":[]},
				   "workload":{"durationSeconds":300,"definition":{"thinkTime":{"pageMs":2500}}},
				   "scenarios":[
				     {"key":"api","engine":"k6","weight":5,"definition":{"script":{"ref":"a.js"}}},
				     {"key":"edit","engine":"playwright","weight":3,"versionId":"v1","definition":{
				        "script":{"type":"playwright-java","ref":"crm.jar","className":"x.Edit"},
				        "data":{"users":{"source":"users.csv","partition":"per-vu"},
				                "customers":{"source":"customers.csv"}},
				        "secrets":[{"env":"CRM_TEST_PASSWORD","credential":"test-users"}],
				        "assertions":[{"metric":"browser_lcp","max":2500},{"metric":"business_outcome_ok","min":0.99}]}},
				     {"key":"browse","engine":"playwright","weight":1,"versionId":"v2","definition":{
				        "script":{"ref":"crm.jar","className":"x.Browse"},"thinkTime":{"pageMs":0}}}
				   ]}}""".formatted(assigned, engineVus, segment, index, count));
	}

	@Test
	void readsOnlyPlaywrightScenarios() {
		BrowserPlan plan = BrowserPlan.of(assignment("0:1", 4, 4, 0, 1));
		assertEquals(List.of("edit", "browse"), plan.scenarios().stream().map(BrowserPlan.ScenarioPlan::key).toList());
		BrowserPlan.ScenarioPlan edit = plan.scenarios().getFirst();
		assertEquals("crm.jar", edit.jar());
		assertEquals("x.Edit", edit.className());
		assertEquals(DataPartition.PER_VU, edit.data().get("users").partition());
		assertEquals(DataPartition.PER_ITERATION, edit.data().get("customers").partition());
		assertEquals("CRM_TEST_PASSWORD", edit.secrets().getFirst().env());
		assertEquals(2500, edit.pauseMs(), "profile think time applies");
		assertEquals(0, plan.scenarios().get(1).pauseMs(), "scenario think time overrides");
		assertEquals(300, plan.durationSeconds());
		assertEquals(30, plan.rampSeconds());
		assertEquals(10, plan.withMaxRamp(10).rampSeconds());
	}

	@Test
	void numbersUsersAndIterationsGloballyAcrossWorkers() {
		BrowserPlan second = BrowserPlan.of(assignment("1/3:2/3", 10, 30, 1, 3));
		assertEquals(10, second.firstUserIndex());
		assertEquals(LongStream.of(1, 4, 7).boxed().toList(),
				LongStream.range(0, 3).map(second::globalIteration).boxed().toList());
		assertEquals(0.5, BrowserPlan.segmentStart("1/2:1"));
		assertEquals(0, BrowserPlan.segmentStart("0:1/2"));
	}

	@Test
	void picksScenariosByWeightAndSpreadsStarts() {
		BrowserPlan plan = BrowserPlan.of(assignment("0:1", 4, 4, 0, 1));
		List<String> picks = LongStream.range(0, 8).mapToObj(i -> plan.pick(i).key()).toList();
		assertEquals(List.of("edit", "edit", "edit", "browse", "edit", "edit", "edit", "browse"), picks);
		assertEquals(List.of(0L, 7500L, 15000L, 22500L),
				List.of(plan.startDelayMs(0), plan.startDelayMs(1), plan.startDelayMs(2), plan.startDelayMs(3)));
	}

	@Test
	void keepsBrowserAssertionsAndAddsTheWorkflowDefault() {
		List<BrowserPlan.Assertion> assertions = BrowserPlan.of(assignment("0:1", 1, 1, 0, 1)).assertions();
		assertEquals(List.of("browser_lcp.p95 <= 2500.0", "browser_workflow_ok.rate >= 0.99"),
				assertions.stream().map(Object::toString).toList());
	}

	@Test
	void rejectsUnusableAssignments() {
		JsonNode none = JSON.readTree("""
				{"assignedVus":1,"configuration":{"environment":{"baseUrl":"http://x"},"workload":{"durationSeconds":5},
				 "scenarios":[{"key":"a","engine":"k6","definition":{}}]}}""");
		assertThrows(IllegalArgumentException.class, () -> BrowserPlan.of(none));
		JsonNode badRef = JSON.readTree("""
				{"assignedVus":1,"configuration":{"environment":{"baseUrl":"http://x"},"workload":{"durationSeconds":5},
				 "scenarios":[{"key":"a","engine":"playwright","definition":{"script":{"ref":"../x.jar","className":"a.B"}}}]}}""");
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> BrowserPlan.of(badRef));
		assertTrue(e.getMessage().contains(".jar file name"), e.getMessage());
	}
}
