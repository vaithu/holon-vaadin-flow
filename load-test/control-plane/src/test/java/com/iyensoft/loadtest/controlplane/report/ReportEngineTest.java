package com.iyensoft.loadtest.controlplane.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.controlplane.domain.MetricDefinition;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.RunStatus;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.domain.RunWorker;
import com.iyensoft.loadtest.controlplane.domain.RunWorkerStatus;
import com.iyensoft.loadtest.controlplane.domain.WorkerKind;
import com.iyensoft.loadtest.controlplane.report.Finding.Severity;
import com.iyensoft.loadtest.controlplane.report.RunComparison.Verdict;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class ReportEngineTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final Instant START = Instant.parse("2025-01-01T10:00:00Z");
	private static final Instant END = START.plusSeconds(100);

	private static final String CONFIG = """
			{"application":{"key":"crm","name":"CRM"},
			 "environment":{"key":"staging","name":"Staging","kind":"staging"},
			 "workload":{"profileKey":"smoke","kind":"load","executor":"constant-vus","peakVus":10,
			             "durationSeconds":60,"browserUsers":0},
			 "scenarios":[{"key":"browse","version":1,"weight":3,"engine":"k6","modifiesData":false}]}
			""";

	private static RunSummary run(long number, int peakVus, RunStatus status) {
		return new RunSummary(UUID.randomUUID(), number, "crm", "staging", "smoke", "label", status, null, peakVus,
				"admin", START, START, END);
	}

	private static ReportData data(List<RunMetric> metrics, String before, String after) {
		return data(run(1, 10, RunStatus.PASSED), CONFIG, List.of(), metrics, before, after);
	}

	private static ReportData data(RunSummary run, String config, List<RunWorker> workers, List<RunMetric> metrics,
			String before, String after) {
		return new ReportData(run, JSON.readTree(config), workers, metrics, before == null ? null : JSON.readTree(before),
				before == null ? null : START, after == null ? null : JSON.readTree(after), after == null ? null : END,
				Map.of("http_req_duration", new MetricDefinition("http_req_duration", "k6", "trend", "ms", false,
						"HTTP request duration")));
	}

	private static RunMetric m(String key, String stat, double value) {
		return new RunMetric(key, MetricIndex.RUN, stat, value);
	}

	private static List<String> ids(List<Finding> findings) {
		return findings.stream().map(Finding::id).toList();
	}

	@Test
	void emptyDataProducesNoFindingsButListsWhatWasNotAssessed() {
		ReportData d = data(List.of(), null, null);
		assertThat(BottleneckAnalyzer.analyze(d, ReportOptions.DEFAULTS)).isEmpty();
		assertThat(BottleneckAnalyzer.notAssessed(d)).anyMatch(s -> s.startsWith("server side"))
				.anyMatch(s -> s.startsWith("load generator capacity"));
	}

	@Test
	void healthyMeasurementsProduceNoWarnings() {
		String ev = """
				{"jvm":{"gcTimeMillis":%d,"heapMaxBytes":1000000000},
				 "sessionMemory":{"lastPostGcHeapBytes":100000000},
				 "vaadin":{"sessionsActive":12,"sessionsCreated":%d},
				 "database":{"deadlocks":0,"lockWaits":0,"tempBytes":0,"blocksHit":%d,"blocksRead":0,
				             "connectionsTotal":10,"connectionsMax":100,"statementsAvailable":true,
				             "transactionsCommitted":%d,"transactionsRolledBack":0,"topStatements":[]}}
				""";
		ReportData d = data(List.of(m("http_req_failed", "rate", 0), m("checks", "rate", 1)),
				ev.formatted(100, 0, 1000, 10), ev.formatted(200, 20, 50000, 500));
		List<Finding> findings = BottleneckAnalyzer.analyze(d, ReportOptions.DEFAULTS);
		assertThat(findings).noneMatch(f -> f.severity() != Severity.INFO);
	}

	@Test
	void rulesFireOnlyAboveTheirThresholds() {
		String before = """
				{"jvm":{"gcTimeMillis":0},"vaadin":{"sessionsCreated":0},
				 "database":{"deadlocks":1,"tempBytes":0,"blocksHit":0,"blocksRead":0,
				   "topStatements":[{"id":"1","statement":"select slow","calls":0,"totalMillis":0,"rows":0}]}}
				""";
		String after = """
				{"jvm":{"gcTimeMillis":12000,"heapMaxBytes":1000},
				 "sessionMemory":{"lastPostGcHeapBytes":800,"heapPerSessionEstimateBytes":1,"idlePostGcHeapBytes":10},
				 "vaadin":{"sessionsActive":50,"sessionsCreated":60},
				 "database":{"deadlocks":3,"lockWaits":2,"tempBytes":4096,"blocksHit":900,"blocksRead":900,
				   "connectionsTotal":90,"connectionsMax":100,"statementsAvailable":true,
				   "topStatements":[{"id":"1","statement":"select slow","calls":20,"totalMillis":2000,"rows":20}]}}
				""";
		ReportData d = data(List.of(m("http_req_failed", "rate", 0.05), m("http_reqs", "count", 1000),
				m("checks", "rate", 0.9), m("dropped_iterations", "count", 7)), before, after);
		List<Finding> findings = BottleneckAnalyzer.analyze(d, ReportOptions.DEFAULTS);
		assertThat(ids(findings)).contains("http-errors", "check-failures", "dropped-iterations", "gc-overhead",
				"heap-pressure", "session-memory-projection", "retained-sessions", "db-connections", "deadlocks",
				"lock-waits", "temp-spill", "cache-hit", "slow-sql");
		assertThat(findings.get(0).severity()).isEqualTo(Severity.CRITICAL);
		Finding deadlocks = findings.stream().filter(f -> f.id().equals("deadlocks")).findFirst().orElseThrow();
		assertThat(deadlocks.evidence()).containsEntry("deadlocks", 2.0);
		Finding gc = findings.stream().filter(f -> f.id().equals("gc-overhead")).findFirst().orElseThrow();
		assertThat(gc.severity()).isEqualTo(Severity.CRITICAL);
	}

	@Test
	void evidenceCounterResetUsesAfterValue() {
		EvidenceDelta e = new EvidenceDelta(JSON.readTree("{\"a\":{\"b\":100}}"), JSON.readTree("{\"a\":{\"b\":5}}"));
		assertThat(e.delta("a.b")).isEqualTo(5.0);
		assertThat(e.delta("a.missing")).isNull();
	}

	@Test
	void saturatedWorkerIsReported() {
		ObjectNode health = JSON.createObjectNode();
		health.putObject("capacity").put("saturated", true).put("cpuP90", 0.95).put("recommendedMaxVus", 4);
		RunWorker w = new RunWorker(UUID.randomUUID(), "w1", WorkerKind.K6, 10, RunWorkerStatus.FINISHED, health,
				START, END);
		ReportData d = data(run(1, 10, RunStatus.PASSED), CONFIG, List.of(w), List.of(), null, null);
		assertThat(ids(BottleneckAnalyzer.analyze(d, ReportOptions.DEFAULTS))).containsExactly("generator-saturated");
		assertThat(BottleneckAnalyzer.notAssessed(d)).noneMatch(s -> s.startsWith("load generator capacity"));
	}

	@Test
	void comparisonAppliesToleranceAndDirection() {
		ReportData baseline = data(List.of(m("http_req_duration", "p95", 100), m("http_reqs", "rate", 50),
				m("http_req_failed", "rate", 0.001), m("http_req_duration", "med", 10)), null, null);
		ReportData current = data(List.of(m("http_req_duration", "p95", 150), m("http_reqs", "rate", 60),
				m("http_req_failed", "rate", 0.003), m("http_req_duration", "med", 10.5)), null, null);
		RunComparison.Result r = RunComparison.compare(current, baseline, ReportOptions.DEFAULTS);
		assertThat(r.comparable()).isTrue();
		assertThat(verdict(r, "http_req_duration", "p95")).isEqualTo(Verdict.WORSE);
		assertThat(verdict(r, "http_reqs", "rate")).isEqualTo(Verdict.BETTER);
		assertThat(verdict(r, "http_req_failed", "rate")).isEqualTo(Verdict.UNCHANGED);
		assertThat(verdict(r, "http_req_duration", "med")).isEqualTo(Verdict.UNCHANGED);
		assertThat(r.regressions()).isEqualTo(1);
		assertThat(r.improvements()).isEqualTo(1);
	}

	@Test
	void differentLoadShapeIsNotComparable() {
		ReportData baseline = data(List.of(m("http_req_duration", "p95", 100)), null, null);
		ReportData current = data(run(2, 20, RunStatus.PASSED), CONFIG.replace("\"peakVus\":10", "\"peakVus\":20"),
				List.of(), List.of(m("http_req_duration", "p95", 100)), null, null);
		RunComparison.Result r = RunComparison.compare(current, baseline, ReportOptions.DEFAULTS);
		assertThat(r.comparable()).isFalse();
		assertThat(r.differences()).anyMatch(s -> s.contains("peak"));
	}

	private static Verdict verdict(RunComparison.Result r, String metric, String stat) {
		return r.rows().stream().filter(x -> x.metric().equals(metric) && x.stat().equals(stat)).findFirst()
				.orElseThrow().verdict();
	}

	private static RunMetric t(String tenant, String key, String stat, double value) {
		return new RunMetric(key, MetricIndex.tenantScope(tenant), stat, value);
	}

	private static final String TENANT_CONFIG = CONFIG.replace("\"browserUsers\":0",
			"\"browserUsers\":0,\"definition\":{\"tenantDistribution\":{\"acme\":%d,\"beta\":%d}}");

	@Test
	void tenantResultsAreReportedAndASpreadIsFlagged() {
		List<RunMetric> metrics = List.of(m("http_req_duration", "p95", 200), t("acme", "http_req_duration", "p95", 400),
				t("acme", "iterations", "count", 70), t("beta", "http_req_duration", "p95", 100),
				t("beta", "iterations", "count", 30), t("beta", "business_outcome_ok", "rate", 1));
		ReportData d = data(run(1, 10, RunStatus.PASSED), TENANT_CONFIG.formatted(70, 30), List.of(), metrics, null,
				null);
		List<Finding> findings = BottleneckAnalyzer.analyze(d, ReportOptions.DEFAULTS);
		Finding spread = findings.stream().filter(f -> f.id().equals("tenant-latency-spread")).findFirst()
				.orElseThrow();
		assertThat(spread.evidence()).containsEntry("metric", "http_req_duration");

		ObjectNode report = new ReportBuilder(JSON).build(d, null, ReportOptions.DEFAULTS, END);
		JsonNode tenants = report.path("tenantResults");
		assertThat(tenants).hasSize(2);
		assertThat(tenants.get(0).path("tenant").asString()).isEqualTo("acme");
		assertThat(tenants.get(0).path("loadPercent").asInt()).isEqualTo(70);
		assertThat(tenants.get(0).path("requestP95Ms").asDouble()).isEqualTo(400);
		assertThat(tenants.get(1).path("businessOutcomeRate").asDouble()).isEqualTo(1);
		assertThat(HtmlReportRenderer.render(report)).contains("<h2>Tenants</h2>");

		ReportData close = data(run(1, 10, RunStatus.PASSED), TENANT_CONFIG.formatted(70, 30), List.of(),
				List.of(t("acme", "http_req_duration", "p95", 120), t("beta", "http_req_duration", "p95", 100)), null,
				null);
		assertThat(ids(BottleneckAnalyzer.analyze(close, ReportOptions.DEFAULTS)))
				.doesNotContain("tenant-latency-spread");
	}

	@Test
	void comparisonCoversTenantsAndFlagsADifferentDistribution() {
		ReportData baseline = data(run(1, 10, RunStatus.PASSED), TENANT_CONFIG.formatted(50, 50), List.of(),
				List.of(t("acme", "http_req_duration", "p95", 100), t("beta", "http_req_duration", "p95", 100)), null,
				null);
		ReportData current = data(run(2, 10, RunStatus.PASSED), TENANT_CONFIG.formatted(90, 10), List.of(),
				List.of(t("acme", "http_req_duration", "p95", 300), t("beta", "http_req_duration", "p95", 101)), null,
				null);
		RunComparison.Result r = RunComparison.compare(current, baseline, ReportOptions.DEFAULTS);
		assertThat(r.comparable()).isFalse();
		assertThat(r.differences()).anyMatch(s -> s.startsWith("tenant distribution: baseline [acme=50%, beta=50%]"));
		assertThat(verdict(r, "tenant:acme/http_req_duration", "p95")).isEqualTo(Verdict.WORSE);
		assertThat(verdict(r, "tenant:beta/http_req_duration", "p95")).isEqualTo(Verdict.UNCHANGED);
		assertThat(RunComparison.tenantDistribution(JSON.readTree(CONFIG))).isEqualTo("-");
	}

	@Test
	void serverTimingAndServiceErrorsAreReported() {
		String before = """
				{"vaadin":{"requests":{"uidl":0,"heartbeat":4},"requestMillis":{"uidl":0}},
				 "sessionMemory":{"componentCountSamples":0,"componentCountMean":0,"componentCountMax":0},
				 "services":{"operations":[{"operation":"InvoiceService.save","calls":0,"errors":0,"totalMillis":0}]}}
				""";
		String after = """
				{"vaadin":{"requests":{"uidl":100,"heartbeat":19},"requestMillis":{"uidl":2000}},
				 "sessionMemory":{"componentCountSamples":4,"componentCountMean":12.5,"componentCountMax":20},
				 "services":{"calls":50,"errors":2,
				   "operations":[{"operation":"InvoiceService.save","calls":50,"errors":2,"totalMillis":500}]}}
				""";
		ReportData d = data(List.of(m("vaadin_uidl_duration", "avg", 900)), before, after);
		List<Finding> findings = BottleneckAnalyzer.analyze(d, ReportOptions.DEFAULTS);
		assertThat(ids(findings)).contains("client-server-gap", "service-errors");
		ObjectNode report = new ReportBuilder(JSON).build(d, null, ReportOptions.DEFAULTS, END);
		assertThat(report.at("/server/vaadin/serverUidlMeanMillis").asDouble()).isEqualTo(20);
		assertThat(report.at("/server/vaadin/requestsHeartbeat").asLong()).isEqualTo(15);
		assertThat(report.at("/server/sessionMemory/componentCountMean").asDouble()).isEqualTo(12.5);
		assertThat(report.at("/server/services/errors").asLong()).isEqualTo(2);
		assertThat(HtmlReportRenderer.render(report)).contains("InvoiceService.save");

		ReportData close = data(List.of(m("vaadin_uidl_duration", "avg", 40)), before, after);
		assertThat(ids(BottleneckAnalyzer.analyze(close, ReportOptions.DEFAULTS))).doesNotContain("client-server-gap");
	}

	@Test
	void applicationInvariantViolationsAreCritical() {
		String before = """
				{"crm":{"invariants":{"stockMismatches":0,"crossTenantViolations":1}}}
				""";
		String after = """
				{"crm":{"invariants":{"stockMismatches":3,"crossTenantViolations":1,"invoiceTotalMismatches":0,
				  "note":"ignored"}}}
				""";
		ReportData d = data(List.of(), before, after);
		Finding f = BottleneckAnalyzer.analyze(d, ReportOptions.DEFAULTS).stream()
				.filter(x -> x.id().equals("invariant-violations")).findFirst().orElseThrow();
		assertThat(f.severity()).isEqualTo(Severity.CRITICAL);
		assertThat(f.evidence()).containsOnlyKeys("crm/stockMismatches", "crm/crossTenantViolations");
		assertThat(f.evidence().get("crm/stockMismatches"))
				.isEqualTo(Map.of("violations", 3L, "before", 0L));
		assertThat(BottleneckAnalyzer.notAssessed(d)).noneMatch(s -> s.startsWith("data consistency"));

		ReportData clean = data(List.of(), before, """
				{"crm":{"invariants":{"stockMismatches":0}}}
				""");
		assertThat(ids(BottleneckAnalyzer.analyze(clean, ReportOptions.DEFAULTS))).doesNotContain("invariant-violations");
		ReportData none = data(List.of(), before, "{\"jvm\":{}}");
		assertThat(BottleneckAnalyzer.notAssessed(none)).anyMatch(s -> s.startsWith("data consistency"));
	}

	@Test
	void reportOmitsUnmeasuredValuesAndHtmlEscapesUserText() {
		RunSummary run = new RunSummary(UUID.randomUUID(), 7, "crm", "staging", "smoke",
				"<script>alert(1)</script>", RunStatus.PASSED, null, 10, "admin", START, START, END);
		List<RunMetric> metrics = new ArrayList<>(List.of(m("http_req_duration", "p95", 120),
				m("http_req_duration", "p99", 300), m("http_reqs", "count", 500)));
		ReportData d = data(run, CONFIG, List.of(), metrics, null, null);
		ObjectNode report = new ReportBuilder(JSON).build(d, null, ReportOptions.DEFAULTS, END);
		assertThat(report.path("provisional").asBoolean()).isFalse();
		assertThat(report.path("comparison").isNull() || report.path("comparison").isMissingNode()).isTrue();
		assertThat(report.path("server").path("jvm").has("heapMaxBytes")).isFalse();
		JsonNode latency = report.path("latency");
		assertThat(latency.isArray()).isTrue();

		String html = HtmlReportRenderer.render(report);
		assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;")
				.contains(HtmlReportRenderer.CONTENT_SECURITY_POLICY);
		assertThat(HtmlReportRenderer.esc("a&\"'<>")).isEqualTo("a&amp;&quot;&#39;&lt;&gt;");
	}
}
