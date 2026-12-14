package com.iyensoft.loadtest.playwright;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.microsoft.playwright.Page;

class ScenarioSessionTest {

	static final Page PAGE = (Page) Proxy.newProxyInstance(Page.class.getClassLoader(), new Class<?>[] { Page.class },
			(proxy, method, args) -> {
				throw new UnsupportedOperationException(method.getName());
			});

	@Test
	void parsesCsvWithQuotesAndBlankLines() {
		DataSet set = DataSet.parse("\uFEFFsearch,creditLimit\r\nCustomer 00002,100\n\"Smith, \"\"Jr\"\"\",200\n\n");
		assertEquals(List.of("search", "creditLimit"), set.columns());
		assertEquals(2, set.size());
		assertEquals(Map.of("search", "Smith, \"Jr\"", "creditLimit", "200"), set.row(1));
		assertEquals("Customer 00002", set.row(2).get("search"), "indexes wrap around");
		assertEquals("Customer 00002", set.row(-2).get("search"));
		assertEquals(Map.of("search", "x", "creditLimit", ""), DataSet.parse("search,creditLimit\nx").row(0));
		assertThrows(IllegalStateException.class, () -> DataSet.parse("a\n").row(0));
	}

	@Test
	void partitionsChooseRowsByUserOrIteration() {
		assertEquals(DataPartition.PER_VU, DataPartition.of("per-vu"));
		assertEquals(DataPartition.PER_ITERATION, DataPartition.of(null));
		assertEquals(3, DataPartition.PER_VU.index(3, 99));
		assertEquals(3, DataPartition.PER_TENANT.index(3, 99));
		assertEquals(99, DataPartition.PER_ITERATION.index(3, 99));
		assertEquals(99, DataPartition.SHARED.index(3, 99));
		assertThrows(IllegalArgumentException.class, () -> DataPartition.of("random"));
	}

	@Test
	void sessionGivesRowsSecretsAndTimesSteps() {
		DataSet users = DataSet.parse("username\nuser0001\nuser0002\nuser0003\n");
		DataSet rows = DataSet.parse("search\nA\nB\n");
		List<String> steps = new ArrayList<>();
		ScenarioSession session = ScenarioSession.builder(PAGE).baseUrl("http://app:8080/").userIndex(2).iteration(5)
				.data("users", users, DataPartition.PER_VU).data("rows", rows, DataPartition.PER_ITERATION)
				.secrets(Map.of("CRM_TEST_PASSWORD", "pw")::get)
				.steps((name, nanos, ok) -> steps.add(name + ":" + ok + ":" + (nanos >= 0))).build();

		assertEquals("http://app:8080", session.baseUrl());
		assertEquals("user0003", session.row("users").get("username"));
		assertEquals("B", session.row("rows").get("search"));
		assertTrue(session.hasData("users"));
		assertFalse(session.hasData("tenants"));
		assertThrows(IllegalArgumentException.class, () -> session.row("tenants"));
		assertEquals("pw", session.secret("CRM_TEST_PASSWORD"));
		assertThrows(IllegalStateException.class, () -> session.secret("OTHER"));

		assertEquals(42, session.step("Search", () -> 42));
		assertThrows(IllegalStateException.class, () -> session.step("Save", () -> {
			throw new IllegalStateException("boom");
		}));
		assertEquals(List.of("Search:true:true", "Save:false:true"), steps);
	}

	@Test
	void probeKeepsTheLastLargestPaintPerDocument() throws Exception {
		var constructor = PageProbe.class.getDeclaredConstructor();
		constructor.setAccessible(true);
		PageProbe probe = constructor.newInstance();
		probe.report(new Object[] { "lcp", "d1", 100 });
		probe.report(new Object[] { "lcp", "d1", 250.5 });
		probe.report(new Object[] { "lcp", "d2", 80 });
		probe.report(new Object[] { "fcp", "d1", 90 });
		probe.report(new Object[] { "nav", "d1", 12, 40, 60 });
		probe.report(new Object[] { "nav", "d2", -1, 40, 60 });
		probe.report(new Object[] { "unknown" });
		probe.failedRequest("GET /x -> 500");
		PageProbe.Snapshot s = probe.snapshot();
		assertEquals(List.of(250.5, 80.0), s.lcp());
		assertEquals(List.of(90.0), s.fcp());
		assertEquals(List.of(12.0), s.ttfb(), "negative (unavailable) timings are dropped");
		assertEquals(List.of(40.0, 40.0), s.domContentLoaded());
		assertEquals(1, s.failedRequests());
		assertEquals("/a/b", PageProbe.path("/a/b?token=secret"));
	}
}
