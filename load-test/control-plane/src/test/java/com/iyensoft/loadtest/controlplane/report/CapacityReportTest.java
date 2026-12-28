package com.iyensoft.loadtest.controlplane.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.controlplane.report.CapacityReport.Check;
import com.iyensoft.loadtest.controlplane.report.CapacityReport.Status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class CapacityReportTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final Instant NOW = Instant.parse("2025-01-01T12:00:00Z");
	private static final CapacityReport.Options STAGES = new CapacityReport.Options(List.of(100, 500, 1000), true);

	/** A report of a healthy run as {@link ReportBuilder} would produce it, scaled to {@code users}. */
	private static ObjectNode healthy(long runNumber, int users, String kind) {
		int it = users * 10;
		return (ObjectNode) JSON.readTree("""
				{"run":{"id":"r%1$d","runNumber":%1$d,"label":"stage","status":"passed"},
				 "load":{"profileKey":"p","profileKind":"%3$s","peakVus":%2$d,"protocolUsers":%2$d,"browserUsers":0,
				   "scenarios":[{"key":"invoice","modifiesData":true}]},
				 "throughput":{"iterations":%4$d,"uiInits":%4$d,"logins":%4$d,"uidlRequests":%5$d,"requests":%5$d},
				 "latency":[{"metric":"vaadin_uidl_duration","scope":"run","avg":40,"p95":90},
				            {"metric":"http_req_duration","scope":"run","avg":30,"p95":80}],
				 "errors":{"httpReqFailedRate":0,"checksRate":1,"businessOutcomeRate":1,"uidlOkRate":1,
				           "vaadinAppErrors":0},
				 "tenantResults":[],
				 "workers":[{"name":"w1","status":"finished","capacity":{"saturated":false}}],
				 "server":{"vaadin":{"sessionsCreated":%6$d,"uisCreated":%4$d,"requestsUidl":%5$d,
				             "serverUidlMeanMillis":12,"sessionsActive":5},
				           "services":{"calls":%4$d,"errors":0},
				           "database":{"transactionsCommitted":%5$d,"transactionsRolledBack":0,"deadlocks":0,
				             "rowsFetched":1000,"rowsInserted":10,"rowsUpdated":10,"rowsDeleted":0}},
				 "findings":[]}
				""".formatted(runNumber, users, kind, it, it * 8, it * 2));
	}

	private static Status status(List<Check> checks, String id) {
		return checks.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().status();
	}

	@Test
	void healthyRunPassesEveryCheck() {
		List<Check> checks = CapacityReport.checks(healthy(1, 100, "load"));
		assertThat(checks).hasSize(10).allMatch(c -> c.status() == Status.PASS, "all pass");
	}

	@Test
	void missingEvidenceIsNotMeasuredAndNeverAPass() {
		ObjectNode r = healthy(1, 100, "load");
		r.remove("server");
		((ArrayNode) r.path("workers")).removeAll();
		List<Check> checks = CapacityReport.checks(r);
		for (String id : List.of("sessions", "server-processing", "business-logic", "database-operations",
				"transactions", "response-time", "generator-health")) {
			assertThat(status(checks, id)).as(id).isEqualTo(Status.NOT_MEASURED);
		}
		assertThat(status(checks, "authentication")).isEqualTo(Status.PASS);
	}

	@Test
	void failuresAreAttributedToTheRightCheck() {
		ObjectNode r = healthy(1, 100, "load");
		((ObjectNode) r.path("throughput")).put("logins", 500);
		((ObjectNode) r.at("/server/vaadin")).put("requestsUidl", 10).put("serverUidlMeanMillis", 400);
		((ObjectNode) r.at("/server/database")).put("rowsInserted", 0).put("rowsUpdated", 0).put("deadlocks", 1);
		((ObjectNode) r.path("workers").get(0).path("capacity")).put("saturated", true);
		List<Check> checks = CapacityReport.checks(r);
		assertThat(status(checks, "authentication")).isEqualTo(Status.FAIL);
		assertThat(status(checks, "server-processing")).isEqualTo(Status.FAIL);
		assertThat(status(checks, "database-operations")).isEqualTo(Status.FAIL);
		assertThat(status(checks, "transactions")).isEqualTo(Status.FAIL);
		assertThat(status(checks, "response-time")).isEqualTo(Status.FAIL);
		assertThat(status(checks, "generator-health")).isEqualTo(Status.FAIL);
		assertThat(status(checks, "sessions")).isEqualTo(Status.PASS);
		assertThat(status(checks, "business-logic")).isEqualTo(Status.PASS);

		ObjectNode corrupt = healthy(1, 100, "load");
		((ArrayNode) corrupt.path("findings")).addObject().put("id", "invariant-violations").put("severity",
				"CRITICAL");
		assertThat(status(CapacityReport.checks(corrupt), "business-logic")).isEqualTo(Status.FAIL);
	}

	@Test
	void verifiedCapacityIsTheHighestContiguousPassingStage() {
		ObjectNode failed500 = healthy(3, 500, "load");
		((ObjectNode) failed500.path("errors")).put("httpReqFailedRate", 0.2);
		List<JsonNode> runs = List.of(healthy(1, 100, "load"), healthy(2, 500, "load"), failed500,
				healthy(4, 600, "stress"), healthy(5, 50, "smoke"));
		ObjectNode r = new CapacityReport(JSON).build(runs, null, STAGES, NOW);
		assertThat(r.path("verifiedStage").asInt()).isEqualTo(100);
		JsonNode stages = r.path("stages");
		assertThat(stages.get(0).path("verdict").asString()).isEqualTo("pass");
		assertThat(stages.get(1).path("verdict").asString()).isEqualTo("fail");
		assertThat(stages.get(1).at("/run/runNumber").asLong()).isEqualTo(3);
		assertThat(stages.get(1).path("earlierRuns").get(0).asLong()).isEqualTo(2);
		assertThat(stages.get(2).path("verdict").asString()).isEqualTo("not_run");
		assertThat(r.path("workloads")).hasSize(1);
		assertThat(r.at("/workloads/0/kind").asString()).isEqualTo("stress");
		assertThat(r.at("/unstagedRuns/0/runNumber").asLong()).isEqualTo(5);
		assertThat(r.path("summary").asString()).contains("100-user stage").contains("1000 users is not verified");
		assertThat(r.path("caveats").toString()).contains("shared the host").contains("No negative-control run");
		assertThat(r.at("/stages/0/counts/protocolVirtualUsers").asInt()).isEqualTo(100);
		assertThat(r.at("/stages/0/counts/databaseTransactionsCommitted").asDouble()).isEqualTo(8000);
	}

	@Test
	void negativeControlMustDetectErrorsAndFailTheRun() {
		ObjectNode control = healthy(9, 10, "smoke");
		((ObjectNode) control.path("run")).put("status", "failed");
		((ObjectNode) control.path("throughput")).put("logins", 0);
		((ObjectNode) control.path("errors")).put("checksRate", 0.5);
		ObjectNode r = new CapacityReport(JSON).build(List.of(healthy(1, 100, "load")), control, STAGES, NOW);
		assertThat(r.at("/negativeControl/status").asString()).isEqualTo("pass");
		assertThat(r.path("summary").asString()).contains("Negative control: pass");

		ObjectNode undetected = healthy(9, 10, "smoke");
		ObjectNode r2 = new CapacityReport(JSON).build(List.of(healthy(1, 100, "load")), undetected, STAGES, NOW);
		assertThat(r2.at("/negativeControl/status").asString()).isEqualTo("fail");
	}

	@Test
	void htmlEscapesRunLabels() {
		ObjectNode run = healthy(1, 100, "load");
		((ObjectNode) run.path("run")).put("label", "<img src=x>");
		String html = CapacityReportRenderer.render(new CapacityReport(JSON).build(List.of(run), null, STAGES, NOW));
		assertThat(html).doesNotContain("<img").contains("&lt;img src=x&gt;")
				.contains(HtmlReportRenderer.CONTENT_SECURITY_POLICY).contains("not run");
	}

	@Test
	void stageIsTheLargestAtOrBelowPeakUsers() {
		List<Integer> stages = List.of(100, 500, 1000);
		assertThat(CapacityReport.stageOf(stages, 99)).isNull();
		assertThat(CapacityReport.stageOf(stages, 100)).isEqualTo(100);
		assertThat(CapacityReport.stageOf(stages, 999)).isEqualTo(500);
		assertThat(CapacityReport.stageOf(stages, 20000)).isEqualTo(1000);
	}
}
