package com.iyensoft.loadtest.controlplane.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.controlplane.definition.WorkerAllocator.Capacity;
import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.domain.WorkerKind;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class DefinitionTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static JsonNode json(String text) {
		return JSON.readTree(text);
	}

	// ------------------------------------------------------------------ K6Duration

	@Test
	void parsesK6Durations() {
		assertEquals(30, K6Duration.seconds("30s"));
		assertEquals(90, K6Duration.seconds("1m30s"));
		assertEquals(7200, K6Duration.seconds("2h"));
		assertEquals(0.5, K6Duration.seconds("500ms"));
		assertEquals(3661.5, K6Duration.seconds("1h1m1s500ms"));
		assertFalse(K6Duration.isValid("10"));
		assertFalse(K6Duration.isValid("1 m"));
		assertFalse(K6Duration.isValid(""));
		assertFalse(K6Duration.isValid(null));
	}

	// ------------------------------------------------------------------ workload profiles

	@Test
	void rampingVusShape() {
		WorkloadShape s = WorkloadDefinitionValidator.validate(json("""
				{"executor":"ramping-vus","startVUs":0,"stages":[{"duration":"1m","target":50},
				 {"duration":"5m","target":50},{"duration":"1m","target":0}],
				 "thinkTime":{"actionMs":1500,"pageMs":3000},"thresholds":{"http_req_failed":["rate<0.01"]}}"""));
		assertEquals("ramping-vus", s.executor());
		assertEquals(50, s.peakVus());
		assertEquals(420, s.durationSeconds());
	}

	@Test
	void arrivalRateUsesMaxVus() {
		WorkloadShape s = WorkloadDefinitionValidator.validate(json("""
				{"executor":"constant-arrival-rate","rate":100,"timeUnit":"1s","duration":"10m",
				 "preAllocatedVUs":200,"maxVUs":1000}"""));
		assertEquals(1000, s.peakVus());
		assertEquals(600, s.durationSeconds());
	}

	@Test
	void workloadErrorsAreCollected() {
		ValidationException e = assertThrows(ValidationException.class,
				() -> WorkloadDefinitionValidator.validate(json("""
						{"executor":"constant-vus","vus":0,"duration":"forever",
						 "tenantDistribution":{"a":60,"b":30}}""")));
		assertEquals(3, e.errors().size(), e.errors().toString());
		assertTrue(e.errors().stream().anyMatch(m -> m.contains("tenantDistribution")));
	}

	@Test
	void unknownExecutorRejected() {
		assertThrows(ValidationException.class,
				() -> WorkloadDefinitionValidator.validate(json("{\"executor\":\"per-vu-iterations\"}")));
	}

	@Test
	void plaintextSecretInProfileRejected() {
		ValidationException e = assertThrows(ValidationException.class,
				() -> WorkloadDefinitionValidator.validate(json("""
						{"executor":"constant-vus","vus":1,"duration":"1m","env":{"ADMIN_PASSWORD":"hunter2"}}""")));
		assertEquals(List.of("$.env.ADMIN_PASSWORD looks like a plaintext credential; store a secret reference "
				+ "(docker-secret:, env:, file: or vault:) instead"), e.errors());
	}

	// ------------------------------------------------------------------ scenarios and secrets

	@Test
	void validScenarioReturnsEngine() {
		JsonNode def = json("""
				{"formatVersion":1,"engine":"playwright",
				 "script":{"type":"playwright-java","ref":"crm-scenarios.jar","className":"com.example.CustomerEdit"},
				 "steps":[{"name":"Login"},{"name":"Save","thinkTimeMs":1500}],
				 "data":{"users":{"source":"users.csv","partition":"per-vu"}},
				 "credentials":{"password":"env:CRM_TEST_PASSWORD"}}""");
		assertEquals(WorkerKind.PLAYWRIGHT, ScenarioDefinitionValidator.validate(def, true));
	}

	@Test
	void playwrightScenarioNeedsJarAndClassName() {
		ValidationException e = assertThrows(ValidationException.class, () -> ScenarioDefinitionValidator.validate(
				json("""
						{"engine":"playwright","script":{"type":"vaadin-k6","ref":"ui.spec.ts"}}"""), false));
		assertEquals(List.of("$.script.type must be playwright-java for the playwright engine",
				"$.script.ref must name a .jar artifact for the playwright engine",
				"$.script.className is required and must be a non-empty string"), e.errors());
	}

	@Test
	void browserUsersAreBoundedAndDefaultToZero() {
		assertEquals(0, WorkloadDefinitionValidator.validate(json("""
				{"executor":"constant-vus","vus":10,"duration":"1m"}""")).browserUsers());
		assertEquals(25, WorkloadDefinitionValidator.validate(json("""
				{"executor":"constant-vus","vus":10,"duration":"1m","browserUsers":25}""")).browserUsers());
		assertThrows(ValidationException.class, () -> WorkloadDefinitionValidator.validate(json("""
				{"executor":"constant-vus","vus":10,"duration":"1m","browserUsers":5000}""")));
		assertThrows(ValidationException.class, () -> WorkloadDefinitionValidator.validate(json("""
				{"executor":"constant-vus","vus":10,"duration":"1m","browserUsers":-1}""")));
	}

	@Test
	void sharedRecordsNeedExplicitOptInForWriteScenarios() {
		JsonNode shared = json("""
				{"engine":"k6","script":{"ref":"a.js"},"data":{"customers":{"source":"c.csv","partition":"shared"}}}""");
		assertThrows(ValidationException.class, () -> ScenarioDefinitionValidator.validate(shared, true));
		assertEquals(WorkerKind.K6, ScenarioDefinitionValidator.validate(shared, false));
		JsonNode deliberate = json("""
				{"engine":"k6","script":{"ref":"a.js"},
				 "data":{"customers":{"source":"c.csv","partition":"shared","allowSharedRecords":true}}}""");
		assertEquals(WorkerKind.K6, ScenarioDefinitionValidator.validate(deliberate, true));
	}

	@Test
	void scenarioErrorsIncludePaths() {
		ValidationException e = assertThrows(ValidationException.class,
				() -> ScenarioDefinitionValidator.validate(json("""
						{"formatVersion":2,"engine":"jmeter","script":{},
						 "steps":[{"thinkTimeMs":-1}],"headers":{"Cookie":"JSESSIONID=abc"}}"""), false));
		String all = String.join("\n", e.errors());
		assertTrue(all.contains("$.formatVersion"), all);
		assertTrue(all.contains("engine"), all);
		assertTrue(all.contains("$.script"), all);
		assertTrue(all.contains("$.steps[0]"), all);
		assertTrue(all.contains("$.headers.Cookie"), all);
	}

	@Test
	void secretScannerAcceptsReferencesAndWalksArrays() {
		assertTrue(SecretScanner.scan(json("""
				{"password":"docker-secret:crm_test_password","apiKey":"vault:kv/app/key","token":"",
				 "items":[{"name":"x"}]}""")).isEmpty());
		assertEquals(List.of("$.items[1].sessionId looks like a plaintext credential; store a secret reference "
				+ "(docker-secret:, env:, file: or vault:) instead"),
				SecretScanner.scan(json("{\"items\":[{},{\"sessionId\":\"abc123\"}]}")));
	}

	// ------------------------------------------------------------------ worker allocation

	@Test
	void allocatesProportionallyToCapacity() {
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		UUID c = UUID.randomUUID();
		Map<UUID, Integer> shares = WorkerAllocator.allocate(1000,
				List.of(new Capacity(a, "a", 1000), new Capacity(b, "b", 500), new Capacity(c, "c", 500)));
		assertEquals(500, shares.get(a));
		assertEquals(250, shares.get(b));
		assertEquals(250, shares.get(c));
	}

	@Test
	void remainderGoesToLargestAndNeverExceedsCapacity() {
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		Map<UUID, Integer> shares = new LinkedHashMap<>(WorkerAllocator.allocate(10,
				List.of(new Capacity(a, "a", 3), new Capacity(b, "b", 7))));
		assertEquals(Map.of(a, 3, b, 7), shares);
		Map<UUID, Integer> odd = WorkerAllocator.allocate(5,
				List.of(new Capacity(a, "a", 2), new Capacity(b, "b", 2), new Capacity(UUID.randomUUID(), "c", 2)));
		assertEquals(5, odd.values().stream().mapToInt(Integer::intValue).sum());
		assertTrue(odd.values().stream().allMatch(v -> v <= 2));
	}

	@Test
	void smallRunsSkipWorkersWithNoShare() {
		UUID a = UUID.randomUUID();
		Map<UUID, Integer> shares = WorkerAllocator.allocate(1,
				List.of(new Capacity(a, "a", 500), new Capacity(UUID.randomUUID(), "b", 500)));
		assertEquals(1, shares.size());
		assertEquals(1, shares.values().iterator().next());
	}

	@Test
	void insufficientCapacityIsAConflict() {
		assertThrows(ConflictException.class, () -> WorkerAllocator.allocate(10_000,
				List.of(new Capacity(UUID.randomUUID(), "a", 2000))));
		assertThrows(ConflictException.class, () -> WorkerAllocator.allocate(1, List.of()));
	}
}
