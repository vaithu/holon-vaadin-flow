package com.iyensoft.loadtest.controlplane.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.zip.Deflater;

import org.HdrHistogram.DoubleHistogram;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

import com.iyensoft.loadtest.controlplane.definition.K6SummaryImporterTest;
import com.iyensoft.loadtest.controlplane.report.HtmlReportRenderer;
import com.iyensoft.loadtest.controlplane.service.RunService;
import com.iyensoft.loadtest.controlplane.service.WorkerService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Drives the REST API over real HTTP against an embedded PostgreSQL migrated with the platform schema: register an
 * application, environment and scenario; register workers; create, start, ingest and complete a run.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"loadtest.security.admin-username=admin", "loadtest.security.admin-password=admin-test-password",
		"loadtest.security.worker-username=worker", "loadtest.security.worker-password=worker-test-password",
		"loadtest.workers.health-check-interval-ms=3600000", "vaadin.launch-browser=false" })
@ActiveProfiles("embedded-pg")
class ControlPlaneApiTest {

	private static final String ADMIN = "admin:admin-test-password";
	private static final String WORKER = "worker:worker-test-password";
	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final HttpClient http = HttpClient.newHttpClient();

	@LocalServerPort
	int port;

	@Autowired
	WorkerService workerService;

	@Autowired
	RunService runService;

	@Autowired
	JdbcClient jdbc;

	record Response(int status, JsonNode body) {
	}

	private Response call(String method, String path, String user, Object body) throws IOException, InterruptedException {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Accept", "application/json");
		if (user != null) {
			request.header("Authorization",
					"Basic " + Base64.getEncoder().encodeToString(user.getBytes(StandardCharsets.UTF_8)));
		}
		if (body == null) {
			request.method(method, BodyPublishers.noBody());
		} else {
			String text = body instanceof String s ? s : JSON.writeValueAsString(body);
			request.header("Content-Type", "application/json").method(method, BodyPublishers.ofString(text));
		}
		var response = http.send(request.build(), BodyHandlers.ofString());
		String text = response.body();
		JsonNode json = text == null || text.isBlank() ? JSON.missingNode() : readOrText(text);
		return new Response(response.statusCode(), json);
	}

	private long reportCount(String runId) {
		return jdbc.sql("SELECT count(*) FROM report WHERE test_run_id = :id").param("id", UUID.fromString(runId))
				.query(Long.class).single();
	}

	private static JsonNode readOrText(String text) {
		try {
			return JSON.readTree(text);
		} catch (RuntimeException e) {
			return JSON.getNodeFactory().stringNode(text);
		}
	}

	private Response ok(String method, String path, String user, Object body, int expected)
			throws IOException, InterruptedException {
		Response r = call(method, path, user, body);
		assertEquals(expected, r.status(), method + " " + path + " -> " + r.body());
		return r;
	}

	@Test
	void securityRequiresCredentialsAndSeparatesRoles() throws Exception {
		assertEquals(401, call("GET", "/api/v1/applications", null, null).status());
		assertEquals(401, call("GET", "/api/v1/applications", "admin:wrong-password-x", null).status());
		assertEquals(403, call("GET", "/api/v1/applications", WORKER, null).status());
		assertEquals(403, call("POST", "/api/v1/runs", WORKER, "{}").status());
		assertEquals(200, call("GET", "/api/v1/metric-definitions", WORKER, null).status());
		assertEquals(200, call("GET", "/api/v1/applications", ADMIN, null).status());
	}

	@Test
	void builtinProfilesAreValidAndReadOnly() throws Exception {
		JsonNode profiles = ok("GET", "/api/v1/profiles", ADMIN, null, 200).body();
		Set<String> keys = new HashSet<>();
		profiles.forEach(p -> {
			keys.add(p.path("key").asString());
			assertTrue(p.path("builtin").asBoolean(false));
		});
		assertTrue(keys.containsAll(Set.of("smoke", "load-50", "stress-1000", "spike-500", "soak-100")), keys.toString());

		var update = JSON.createObjectNode().put("key", "smoke").put("name", "x").put("kind", "smoke");
		update.set("definition", profiles.get(0).path("definition"));
		assertEquals(409, call("PUT", "/api/v1/profiles/smoke", ADMIN, update).status());
		assertEquals(409, call("DELETE", "/api/v1/profiles/smoke", ADMIN, null).status());

		var bad = JSON.createObjectNode().put("key", "bad-profile").put("name", "Bad").put("kind", "custom");
		bad.putObject("definition").put("executor", "constant-vus").put("vus", 0).put("duration", "1m");
		Response rejected = call("POST", "/api/v1/profiles", ADMIN, bad);
		assertEquals(400, rejected.status(), rejected.body().toString());
		assertTrue(rejected.body().path("errors").isArray(), rejected.body().toString());
	}

	@Test
	void fullRunLifecycle() throws Exception {
		String app = "/api/v1/applications/crm";

		// ---- application, environments, credentials, tenants
		ok("POST", "/api/v1/applications", ADMIN, JSON.readTree("""
				{"key":"crm","name":"CRM","vaadinVersion":"25.3.1","springBootVersion":"4.1.1","javaVersion":"25"}"""),
				201);
		ok("POST", app + "/environments", ADMIN, JSON.readTree("""
				{"key":"test","name":"Test","kind":"test","baseUrl":"http://crm-app:8080","allowDestructive":false}"""),
				201);
		ok("POST", app + "/environments", ADMIN, JSON.readTree("""
				{"key":"prod","name":"Prod","kind":"production","baseUrl":"https://crm.example.com"}"""), 201);
		assertEquals(400, call("POST", app + "/environments", ADMIN, JSON.readTree("""
				{"key":"prod2","name":"Prod","kind":"production","baseUrl":"https://crm.example.com",
				 "allowDestructive":true}""")).status());
		assertEquals(400, call("POST", app + "/environments", ADMIN, JSON.readTree("""
				{"key":"x","name":"X","kind":"test","baseUrl":"http://user:pw@crm"}""")).status());

		String env = app + "/environments/test";
		Response plaintext = call("PUT", env + "/credentials/test-users", ADMIN,
				JSON.readTree("{\"username\":\"loadtest\",\"secretRef\":\"hunter2\"}"));
		assertEquals(400, plaintext.status(), plaintext.body().toString());
		ok("PUT", env + "/credentials/test-users", ADMIN,
				JSON.readTree("{\"username\":\"loadtest\",\"secretRef\":\"docker-secret:crm_test_password\"}"), 200);
		ok("PUT", env + "/tenants/acme", ADMIN, JSON.readTree("{\"name\":\"Acme\",\"userCount\":500}"), 200);
		assertEquals(1, ok("GET", env + "/tenants", ADMIN, null, 200).body().size());

		// ---- scenarios
		ok("POST", app + "/scenarios", ADMIN,
				JSON.readTree("{\"key\":\"browse\",\"name\":\"Browse customers\",\"modifiesData\":false}"), 201);
		ok("POST", app + "/scenarios", ADMIN,
				JSON.readTree("{\"key\":\"edit\",\"name\":\"Edit customer\",\"modifiesData\":true}"), 201);
		String definition = """
				{"formatVersion":1,"engine":"k6","script":{"ref":"crm/browse.js"},
				 "steps":[{"name":"Login"},{"name":"Open customers","thinkTimeMs":1500}],
				 "data":{"users":{"source":"users.csv","partition":"per-vu"}}}""";
		Response v1 = ok("POST", app + "/scenarios/browse/versions", ADMIN,
				JSON.readTree("{\"definition\":" + definition + "}"), 201);
		assertEquals(1, v1.body().path("version").asInt());
		assertEquals("admin", v1.body().path("createdBy").asString());
		ok("POST", app + "/scenarios/edit/versions", ADMIN, JSON.readTree("{\"definition\":" + definition + "}"), 201);
		Response secretInScenario = call("POST", app + "/scenarios/browse/versions", ADMIN, JSON.readTree("""
				{"definition":{"engine":"k6","script":{"ref":"a.js"},"headers":{"Cookie":"JSESSIONID=abc"}}}"""));
		assertEquals(400, secretInScenario.status());

		// ---- runs that must be refused
		assertEquals(409, call("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
				{"applicationKey":"crm","environmentKey":"test","profileKey":"load-50",
				 "scenarios":[{"scenarioKey":"edit"}]}""")).status());
		assertEquals(409, call("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
				{"applicationKey":"crm","environmentKey":"prod","profileKey":"smoke",
				 "scenarios":[{"scenarioKey":"browse"}]}""")).status());

		// ---- create a run; it cannot start without workers
		JsonNode run = ok("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
				{"applicationKey":"crm","environmentKey":"test","profileKey":"load-50","label":"api test",
				 "scenarios":[{"scenarioKey":"browse"}]}"""), 201).body();
		String runId = run.path("id").asString();
		assertEquals("pending", run.path("status").asString());
		assertEquals(50, run.path("peakVus").asInt());
		assertEquals(409, call("POST", "/api/v1/runs/" + runId + "/start", ADMIN, null).status());
		assertEquals(409, call("POST", "/api/v1/runs/" + runId + "/metrics", WORKER, "[]").status());

		JsonNode snapshot = ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("configuration");
		assertEquals("docker-secret:crm_test_password",
				snapshot.path("environment").path("credentials").path(0).path("secretRef").asString(), snapshot.toString());
		assertTrue(!snapshot.toString().contains("hunter2"));

		// ---- workers
		List<String> workerIds = new ArrayList<>();
		for (String name : List.of("k6-a", "k6-b")) {
			JsonNode w = ok("POST", "/api/v1/workers/register", WORKER, JSON.readTree("""
					{"name":"%s","kind":"k6","host":"10.0.0.1","toolVersion":"1.4.2","maxVus":30}""".formatted(name)),
					200).body();
			assertEquals("online", w.path("status").asString());
			workerIds.add(w.path("id").asString());
			ok("POST", "/api/v1/workers/" + w.path("id").asString() + "/heartbeat", WORKER,
					JSON.readTree("{\"healthy\":true,\"health\":{\"cpu\":0.2}}"), 200);
		}

		// ---- start: 50 VUs over two workers of 30
		JsonNode detail = ok("POST", "/api/v1/runs/" + runId + "/start", ADMIN, null, 200).body();
		assertEquals("running", detail.path("run").path("status").asString());
		int total = 0;
		for (JsonNode w : detail.path("workers")) {
			total += w.path("assignedVus").asInt();
			assertTrue(w.path("assignedVus").asInt() <= 30);
		}
		assertEquals(50, total);
		for (String id : workerIds) {
			assertEquals("busy", ok("GET", "/api/v1/workers/" + id, ADMIN, null, 200).body().path("status").asString());
			JsonNode assignments = ok("GET", "/api/v1/workers/" + id + "/assignments", WORKER, null, 200).body();
			assertEquals(1, assignments.size());
			assertEquals(runId, assignments.get(0).path("runId").asString());
			ok("PUT", "/api/v1/runs/" + runId + "/workers/" + id, WORKER,
					JSON.readTree("{\"status\":\"running\",\"health\":{\"cpu\":0.5}}"), 204);
		}
		assertEquals(404, call("PUT", "/api/v1/runs/" + runId + "/workers/" + UUID.randomUUID(), WORKER,
				JSON.readTree("{\"status\":\"running\"}")).status());

		// ---- results
		JsonNode imported = ok("POST", "/api/v1/runs/" + runId + "/results/k6-summary", WORKER,
				K6SummaryImporterTest.fixture("k6-summary-vu10.json"), 200).body();
		assertTrue(imported.path("stored").asInt() > 10, imported.toString());
		assertTrue(imported.path("ignored").toString().contains("data_received"), imported.toString());
		ok("POST", "/api/v1/runs/" + runId + "/metrics", WORKER, JSON.readTree("""
				[{"metricKey":"business_outcome_ok","scope":"scenario:browse","stat":"rate","value":0.995}]"""), 200);
		assertEquals(400, call("POST", "/api/v1/runs/" + runId + "/metrics", WORKER, JSON.readTree("""
				[{"metricKey":"no_such_metric","scope":"run","stat":"avg","value":1}]""")).status());
		assertEquals(400, call("POST", "/api/v1/runs/" + runId + "/metrics", WORKER, JSON.readTree("""
				[{"metricKey":"http_req_duration","scope":"run","stat":"p42","value":1}]""")).status());

		JsonNode metrics = ok("GET", "/api/v1/runs/" + runId + "/metrics", ADMIN, null, 200).body();
		boolean foundP95 = false;
		for (JsonNode m : metrics) {
			if (m.path("metricKey").asString().equals("http_req_duration") && m.path("stat").asString().equals("p95")) {
				assertEquals(86.26991499999998, m.path("value").asDouble());
				foundP95 = true;
			}
		}
		assertTrue(foundP95);

		ok("PUT", "/api/v1/runs/" + runId + "/evidence/before", WORKER,
				K6SummaryImporterTest.fixture("evidence-before.json"), 200);
		ok("PUT", "/api/v1/runs/" + runId + "/evidence/after", WORKER,
				K6SummaryImporterTest.fixture("evidence-after.json"), 200);
		assertEquals(400, call("PUT", "/api/v1/runs/" + runId + "/evidence/after", WORKER,
				JSON.readTree("{\"db\":{\"password\":\"secret\"}}")).status());
		assertEquals(2, ok("GET", "/api/v1/runs/" + runId + "/evidence", ADMIN, null, 200).body().size());

		// ---- complete: workers are released
		assertEquals(400, call("POST", "/api/v1/runs/" + runId + "/complete", WORKER,
				JSON.readTree("{\"status\":\"aborted\"}")).status());
		JsonNode done = ok("POST", "/api/v1/runs/" + runId + "/complete", WORKER,
				JSON.readTree("{\"status\":\"passed\",\"reason\":\"all thresholds met\"}"), 200).body();
		assertEquals("passed", done.path("status").asString());
		assertTrue(!done.path("finishedAt").isNull());
		for (String id : workerIds) {
			assertEquals("online", ok("GET", "/api/v1/workers/" + id, ADMIN, null, 200).body().path("status").asString());
		}
		ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("workers")
				.forEach(w -> assertEquals("finished", w.path("status").asString()));
		assertEquals(409, call("POST", "/api/v1/runs/" + runId + "/abort", ADMIN, null).status());
		assertEquals(409, call("DELETE", app + "/scenarios/browse", ADMIN, null).status());

		JsonNode listed = ok("GET", "/api/v1/runs?applicationKey=crm&status=passed", ADMIN, null, 200).body();
		assertEquals(1, listed.size());

		// ---- reports: generated from stored results, cached for finished runs, invalidated by new results
		String runPath = "/api/v1/runs/" + runId;
		assertEquals(403, call("GET", runPath + "/report", WORKER, null).status());
		JsonNode report = ok("GET", runPath + "/report", ADMIN, null, 200).body();
		assertEquals(1, report.path("formatVersion").asInt());
		assertEquals(runId, report.path("run").path("id").asString());
		assertTrue(!report.path("provisional").asBoolean(), report.toString());
		assertTrue(report.path("findings").isArray());
		assertTrue(report.path("notAssessed").isArray() && !report.path("notAssessed").isEmpty());
		assertTrue(report.path("comparison").isNull() || report.path("comparison").isMissingNode(),
				"no earlier passed run, so no baseline: " + report.path("comparison"));
		JsonNode duration = null;
		for (JsonNode l : report.path("latency")) {
			if (l.path("metric").asString().equals("http_req_duration") && l.path("scope").asString().equals("run")) {
				duration = l;
			}
		}
		assertTrue(duration != null, report.path("latency").toString());
		assertEquals(86.27, duration.path("p95").asDouble(), 0.01, duration.toString());
		assertEquals(2L, reportCount(runId));

		HttpResponse<byte[]> html = download(runPath + "/report.html", ADMIN);
		assertEquals(200, html.statusCode());
		assertTrue(html.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
		assertEquals(HtmlReportRenderer.CONTENT_SECURITY_POLICY,
				html.headers().firstValue("Content-Security-Policy").orElse(""));
		String page = new String(html.body(), StandardCharsets.UTF_8);
		assertTrue(page.contains("api test") && !page.contains("<script"), page);

		assertEquals(400, call("GET", runPath + "/report?baseline=" + runId, ADMIN, null).status());
		assertEquals(400, call("GET", runPath + "/report?baseline=not-a-uuid", ADMIN, null).status());
		assertTrue(ok("GET", runPath + "/report?baseline=none&targetUsers=500", ADMIN, null, 200).body()
				.path("targetUsers").asInt() == 500);

		JsonNode export = ok("GET", runPath + "/export", ADMIN, null, 200).body();
		assertEquals(metrics.size(), export.path("metrics").size());
		assertTrue(export.path("metricDefinitions").size() > 0);
		HttpResponse<byte[]> csv = download(runPath + "/metrics.csv", ADMIN);
		assertEquals(200, csv.statusCode());
		String csvText = new String(csv.body(), StandardCharsets.UTF_8);
		assertTrue(csvText.startsWith("metric_key,scope,stat,value,unit\r\n"), csvText);
		assertEquals(metrics.size() + 1, csvText.split("\r\n").length);

		ok("PUT", runPath + "/evidence/after", WORKER, K6SummaryImporterTest.fixture("evidence-after.json"), 200);
		assertEquals(0L, reportCount(runId));
		ok("POST", runPath + "/report", ADMIN, null, 200);
		assertEquals(2L, reportCount(runId));

		// ---- capacity report over finished runs
		JsonNode capacity = ok("GET", "/api/v1/capacity-report?runs=" + runId + "&stages=1,100000", ADMIN, null, 200)
				.body();
		assertEquals(runId, capacity.at("/stages/0/run/id").asString(), capacity.toString());
		assertEquals(10, capacity.at("/stages/0/checks").size());
		assertEquals("not_run", capacity.at("/stages/1/verdict").asString());
		assertEquals(400, call("GET", "/api/v1/capacity-report?runs=" + runId + "&stages=0", ADMIN, null).status());
		assertEquals(400, call("GET", "/api/v1/capacity-report?runs=" + runId + "&negativeControl=" + runId, ADMIN,
				null).status());
		assertEquals(403, call("GET", "/api/v1/capacity-report?runs=" + runId, WORKER, null).status());
		HttpResponse<byte[]> capacityHtml = download("/api/v1/capacity-report.html?runs=" + runId, ADMIN);
		assertEquals(200, capacityHtml.statusCode());
		assertTrue(new String(capacityHtml.body(), StandardCharsets.UTF_8).contains("<h2>Stages</h2>"));

		// ---- a worker that stops sending heartbeats goes offline and can then be removed
		jdbc.sql("UPDATE worker SET last_heartbeat_at = now() - interval '5 minutes' WHERE id = :id")
				.param("id", UUID.fromString(workerIds.get(0))).update();
		assertTrue(workerService.markStaleWorkers() >= 1);
		assertEquals("offline",
				ok("GET", "/api/v1/workers/" + workerIds.get(0), ADMIN, null, 200).body().path("status").asString());
		// it has run history, so it is kept for traceability
		assertEquals(409, call("DELETE", "/api/v1/workers/" + workerIds.get(0), ADMIN, null).status());
	}

	@Test
	void abortReleasesWorkersAndFailsAssignmentsOfStaleWorkers() throws Exception {
		String app = "/api/v1/applications/billing";
		ok("POST", "/api/v1/applications", ADMIN, JSON.readTree("{\"key\":\"billing\",\"name\":\"Billing\"}"), 201);
		ok("POST", app + "/environments", ADMIN, JSON.readTree("""
				{"key":"local","name":"Local","kind":"local","baseUrl":"http://localhost:8080","allowDestructive":true}"""), 201);
		ok("POST", app + "/scenarios", ADMIN, JSON.readTree("{\"key\":\"ui\",\"name\":\"UI journey\"}"), 201);
		ok("POST", app + "/scenarios/ui/versions", ADMIN, JSON.readTree("""
				{"definition":{"engine":"playwright","script":{"type":"playwright-java","ref":"billing-ui.jar",
				 "className":"com.example.billing.UiScenario"}}}"""), 201);
		String worker = ok("POST", "/api/v1/workers/register", WORKER, JSON.readTree("""
				{"name":"pw-1","kind":"playwright","host":"10.0.0.2","maxVus":5}"""), 200).body().path("id").asString();

		JsonNode noBrowsers = call("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
				{"applicationKey":"billing","environmentKey":"local","profileKey":"smoke",
				 "scenarios":[{"scenarioKey":"ui"}]}""")).body();
		assertTrue(noBrowsers.toString().contains("browserUsers is 0"), noBrowsers.toString());

		String run1 = ok("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
				{"applicationKey":"billing","environmentKey":"local","profileKey":"smoke",
				 "scenarios":[{"scenarioKey":"ui"}],"browserUsers":3}"""), 201).body().path("id").asString();
		JsonNode started = ok("POST", "/api/v1/runs/" + run1 + "/start", ADMIN, null, 200).body();
		assertEquals(3, started.path("workers").path(0).path("assignedVus").asInt(), started.toString());
		assertEquals(3, started.path("configuration").path("workload").path("browserUsers").asInt());
		JsonNode aborted = ok("POST", "/api/v1/runs/" + run1 + "/abort", ADMIN,
				JSON.readTree("{\"reason\":\"operator stop\"}"), 200).body();
		assertEquals("aborted", aborted.path("status").asString());
		assertEquals("operator stop", aborted.path("statusReason").asString());
		assertEquals("online", ok("GET", "/api/v1/workers/" + worker, ADMIN, null, 200).body().path("status").asString());

		String run2 = ok("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
				{"applicationKey":"billing","environmentKey":"local","profileKey":"smoke",
				 "scenarios":[{"scenarioKey":"ui"}],"browserUsers":2}"""), 201).body().path("id").asString();
		ok("POST", "/api/v1/runs/" + run2 + "/start", ADMIN, null, 200);
		jdbc.sql("UPDATE worker SET last_heartbeat_at = now() - interval '5 minutes' WHERE id = :id")
				.param("id", UUID.fromString(worker)).update();
		workerService.markStaleWorkers();
		JsonNode afterLoss = ok("GET", "/api/v1/runs/" + run2, ADMIN, null, 200).body();
		assertEquals("failed", afterLoss.path("workers").path(0).path("status").asString(), afterLoss.toString());
		assertEquals("offline", ok("GET", "/api/v1/workers/" + worker, ADMIN, null, 200).body().path("status").asString());
	}

	record Part(String name, String filename, String contentType, byte[] content) {

		static Part json(String name, String json) {
			return new Part(name, null, "application/json", json.getBytes(StandardCharsets.UTF_8));
		}

		static Part file(String name, String filename, String contentType, String text) {
			return new Part(name, filename, contentType, text.getBytes(StandardCharsets.UTF_8));
		}
	}

	private Response multipart(String path, String user, List<Part> parts) throws IOException, InterruptedException {
		String boundary = "----loadtest" + UUID.randomUUID();
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		for (Part p : parts) {
			StringBuilder head = new StringBuilder("--").append(boundary).append("\r\n")
					.append("Content-Disposition: form-data; name=\"").append(p.name()).append('"');
			if (p.filename() != null) {
				head.append("; filename=\"").append(p.filename()).append('"');
			}
			head.append("\r\nContent-Type: ").append(p.contentType()).append("\r\n\r\n");
			body.writeBytes(head.toString().getBytes(StandardCharsets.UTF_8));
			body.writeBytes(p.content());
			body.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
		}
		body.writeBytes(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Accept", "application/json")
				.header("Authorization",
						"Basic " + Base64.getEncoder().encodeToString(user.getBytes(StandardCharsets.UTF_8)))
				.header("Content-Type", "multipart/form-data; boundary=" + boundary)
				.POST(BodyPublishers.ofByteArray(body.toByteArray())).build();
		var response = http.send(request, BodyHandlers.ofString());
		String text = response.body();
		return new Response(response.statusCode(), text == null || text.isBlank() ? JSON.missingNode() : readOrText(text));
	}

	private HttpResponse<byte[]> download(String path, String user) throws IOException, InterruptedException {
		return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Authorization",
						"Basic " + Base64.getEncoder().encodeToString(user.getBytes(StandardCharsets.UTF_8)))
				.GET().build(), BodyHandlers.ofByteArray());
	}

	private static String fixtureText(String name) throws IOException {
		try (InputStream in = ControlPlaneApiTest.class.getResourceAsStream("/fixtures/" + name)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@Test
	void recordingUploadStoresScrubbedArtifactsForWorkers() throws Exception {
		String app = "/api/v1/applications/rec";
		ok("POST", "/api/v1/applications", ADMIN, JSON.readTree("{\"key\":\"rec\",\"name\":\"Recorded\"}"), 201);
		ok("POST", app + "/scenarios", ADMIN, JSON.readTree("{\"key\":\"edit\",\"name\":\"Edit customer\"}"), 201);

		String har = fixtureText("customer-edit.har");
		String users = "username\nreal-user-001\nreal-user-002\n";
		String options = """
				{"parameters":{"Customer 00042":"search","12345":"creditLimit"},
				 "expectTexts":["Customer saved"],"thinkTime":{"actionMs":500,"pageMs":2000}}""";
		Response imported = multipart(app + "/scenarios/edit/recordings", ADMIN, List.of(
				new Part("har", "customer-edit.har", "application/json", har.getBytes(StandardCharsets.UTF_8)),
				Part.json("options", options),
				Part.file("files", "edit-users.csv", "text/csv", users)));
		assertEquals(201, imported.status(), imported.body().toString());
		JsonNode result = imported.body();
		assertTrue(result.path("replayedRequests").asInt() > 0, result.toString());
		JsonNode version = result.path("version");
		assertEquals(1, version.path("version").asInt());
		assertEquals("open-vaadin", version.path("converterId").asString());
		assertTrue(!version.path("converterVersion").asString("").isBlank(), version.toString());
		JsonNode definition = version.path("definition");
		assertEquals("k6", definition.path("engine").asString());
		assertEquals("edit.js", definition.path("script").path("ref").asString(), definition.toString());
		assertEquals("edit-users.csv", definition.path("data").path("users").path("source").asString(),
				definition.toString());
		assertEquals("business-outcome", definition.path("assertions").path(0).path("type").asString(),
				definition.toString());

		Set<String> names = new HashSet<>();
		String scriptSha = null;
		for (JsonNode a : ok("GET", app + "/scenarios/edit/versions/1/artifacts", ADMIN, null, 200).body()) {
			names.add(a.path("name").asString());
			if (a.path("name").asString().equals("edit.js")) {
				scriptSha = a.path("sha256").asString();
			}
		}
		assertTrue(names.containsAll(Set.of("edit.js", "recording.har", "edit-users.csv")), names.toString());
		assertEquals(scriptSha, version.path("scriptSha256").asString());

		String versionId = version.path("id").asString();
		assertEquals(names.size(),
				ok("GET", "/api/v1/scenario-versions/" + versionId + "/artifacts", WORKER, null, 200).body().size());
		String base = "/api/v1/scenario-versions/" + versionId + "/artifacts/";
		HttpResponse<byte[]> script = download(base + "edit.js", WORKER);
		assertEquals(200, script.statusCode());
		assertEquals(scriptSha, script.headers().firstValue("X-Content-SHA256").orElse(""));
		String js = new String(script.body(), StandardCharsets.UTF_8);
		assertTrue(js.contains("SharedArray"), js);
		if (js.contains("__ENV.LOADTEST_PASSWORD")) {
			assertEquals("LOADTEST_PASSWORD", definition.path("secrets").path(0).path("env").asString());
			assertEquals("test-users", definition.path("secrets").path(0).path("credential").asString());
		}
		assertEquals(users, new String(download(base + "edit-users.csv", WORKER).body(), StandardCharsets.UTF_8));
		String recording = new String(download(base + "recording.har", ADMIN).body(), StandardCharsets.UTF_8);
		assertTrue(recording.contains("\"log\""));
		assertEquals(404, download(base + "missing.js", WORKER).statusCode());
		assertEquals(401, download(base + "edit.js", "worker:bad-password-x").statusCode());

		// generated code and the recording cannot be replaced by an upload
		Response replaced = multipart(app + "/scenarios/edit/recordings", ADMIN, List.of(
				new Part("har", "customer-edit.har", "application/json", har.getBytes(StandardCharsets.UTF_8)),
				Part.file("files", "edit.js", "text/javascript", "export default function () {}")));
		assertEquals(400, replaced.status(), replaced.body().toString());
		Response notHar = multipart(app + "/scenarios/edit/recordings", ADMIN,
				List.of(Part.file("har", "x.har", "application/json", "{\"nope\":1}")));
		assertEquals(400, notHar.status(), notHar.body().toString());

		// a hand-written script with its files; the reference must be among them
		String handWritten = """
				{"definition":{"engine":"k6","script":{"ref":"main.js"},
				 "data":{"rows":{"source":"rows.csv","partition":"per-iteration"}},
				 "secrets":[{"env":"APP_PASSWORD","credential":"test-users"}]}}""";
		Response v2 = multipart(app + "/scenarios/edit/versions", ADMIN, List.of(Part.json("version", handWritten),
				Part.file("files", "main.js", "text/javascript", "export default function () {}"),
				Part.file("files", "rows.csv", "text/csv", "id\n1\n")));
		assertEquals(201, v2.status(), v2.body().toString());
		assertEquals(2, v2.body().path("version").asInt());
		Response wrongRef = multipart(app + "/scenarios/edit/versions", ADMIN, List.of(Part.json("version", handWritten),
				Part.file("files", "other.js", "text/javascript", "export default function () {}")));
		assertEquals(400, wrongRef.status(), wrongRef.body().toString());
		Response badSecret = call("POST", app + "/scenarios/edit/versions", ADMIN, JSON.readTree("""
				{"definition":{"engine":"k6","script":{"ref":"main.js"},
				 "secrets":[{"env":"lower case","credential":"nope"}]}}"""));
		assertEquals(400, badSecret.status(), badSecret.body().toString());
		Response badName = multipart(app + "/scenarios/edit/versions", ADMIN, List.of(Part.json("version", handWritten),
				Part.file("files", "../main.js", "text/javascript", "x")));
		assertEquals(400, badName.status(), badName.body().toString());
	}

	@Test
	void workersGetExecutionSegmentsAndRunsCompleteFromWorkerReports() throws Exception {
		String app = "/api/v1/applications/seg";
		ok("POST", "/api/v1/applications", ADMIN, JSON.readTree("{\"key\":\"seg\",\"name\":\"Segments\"}"), 201);
		ok("POST", app + "/environments", ADMIN, JSON.readTree("""
				{"key":"local","name":"Local","kind":"local","baseUrl":"http://localhost:8080","allowDestructive":true}"""), 201);
		ok("POST", app + "/scenarios", ADMIN, JSON.readTree("{\"key\":\"browse\",\"name\":\"Browse\"}"), 201);
		ok("POST", app + "/scenarios/browse/versions", ADMIN, JSON.readTree("""
				{"definition":{"engine":"k6","script":{"ref":"browse.js"}}}"""), 201);
		for (String name : List.of("k6-seg-1", "k6-seg-2", "k6-seg-3")) {
			ok("POST", "/api/v1/workers/register", WORKER, JSON.readTree("""
					{"name":"%s","kind":"k6","host":"10.0.0.9","maxVus":20}""".formatted(name)), 200);
		}

		// passed, failed (thresholds crossed), error (a worker failed)
		for (String outcome : List.of("passed", "failed", "error")) {
			String runId = ok("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
					{"applicationKey":"seg","environmentKey":"local","profileKey":"load-50",
					 "scenarios":[{"scenarioKey":"browse"}]}"""), 201).body().path("id").asString();
			JsonNode started = ok("POST", "/api/v1/runs/" + runId + "/start", ADMIN, null, 200).body();
			List<String> ids = new ArrayList<>();
			started.path("workers").forEach(w -> ids.add(w.path("workerId").asString()));
			assertTrue(ids.size() >= 2, started.toString());

			Set<String> sequences = new HashSet<>();
			Set<String> segments = new HashSet<>();
			int evidence = 0;
			for (String id : ids) {
				JsonNode a = ok("GET", "/api/v1/workers/" + id + "/assignments", WORKER, null, 200).body().path(0);
				assertEquals(runId, a.path("runId").asString());
				assertEquals("k6", a.path("engine").asString(), a.toString());
				assertEquals(50, a.path("engineVus").asInt(), a.toString());
				assertEquals(ids.size(), a.path("workerCount").asInt());
				assertEquals("assigned", a.path("status").asString(), a.toString());
				assertEquals(ids.size() - 1, a.path("otherWorkersActive").asInt(), a.toString());
				sequences.add(a.path("executionSegmentSequence").asString());
				segments.add(a.path("executionSegment").asString());
				evidence += a.path("captureEvidence").asBoolean(false) ? 1 : 0;
			}
			assertEquals(1, sequences.size(), sequences.toString());
			assertEquals(ids.size(), segments.size(), segments.toString());
			assertTrue(segments.stream().anyMatch(s -> s.startsWith("0:")), segments.toString());
			assertTrue(segments.stream().anyMatch(s -> s.endsWith(":1")), segments.toString());
			assertEquals(1, evidence);

			for (int i = 0; i < ids.size(); i++) {
				boolean last = i == ids.size() - 1;
				ok("PUT", "/api/v1/runs/" + runId + "/workers/" + ids.get(i), WORKER,
						JSON.readTree("{\"status\":\"running\"}"), 204);
				String report = switch (outcome) {
					case "failed" -> last ? "{\"status\":\"finished\",\"health\":{\"thresholdsPassed\":false}}"
							: "{\"status\":\"finished\",\"health\":{\"thresholdsPassed\":true}}";
					case "error" -> last ? "{\"status\":\"failed\",\"health\":{\"exitCode\":107}}"
							: "{\"status\":\"finished\",\"health\":{\"thresholdsPassed\":true}}";
					default -> "{\"status\":\"finished\",\"health\":{\"thresholdsPassed\":true}}";
				};
				if (!last) {
					ok("PUT", "/api/v1/runs/" + runId + "/workers/" + ids.get(i), WORKER, JSON.readTree(report), 204);
					assertEquals("running",
							ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("run").path("status")
									.asString());
					assertEquals(ids.size() - 2 - i, ok("GET", "/api/v1/workers/" + ids.get(ids.size() - 1)
							+ "/assignments", WORKER, null, 200).body().path(0).path("otherWorkersActive").asInt());
				} else {
					ok("PUT", "/api/v1/runs/" + runId + "/workers/" + ids.get(i), WORKER, JSON.readTree(report), 204);
				}
			}
			JsonNode done = ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body();
			assertEquals(outcome, done.path("run").path("status").asString(), done.toString());
			for (String id : ids) {
				assertEquals("online", ok("GET", "/api/v1/workers/" + id, ADMIN, null, 200).body().path("status")
						.asString());
			}
		}
		// leave no online k6 workers behind for tests that expect none
		jdbc.sql("UPDATE worker SET last_heartbeat_at = now() - interval '5 minutes' WHERE name LIKE 'k6-seg-%'")
				.update();
		workerService.markStaleWorkers();
	}

	@Test
	void workersStartTogetherAndUploadMergeablePartials() throws Exception {
		String app = "/api/v1/applications/bar";
		ok("POST", "/api/v1/applications", ADMIN, JSON.readTree("{\"key\":\"bar\",\"name\":\"Barrier\"}"), 201);
		ok("POST", app + "/environments", ADMIN, JSON.readTree("""
				{"key":"local","name":"Local","kind":"local","baseUrl":"http://localhost:8080","allowDestructive":true}"""), 201);
		ok("POST", app + "/scenarios", ADMIN, JSON.readTree("{\"key\":\"browse\",\"name\":\"Browse\"}"), 201);
		ok("POST", app + "/scenarios/browse/versions", ADMIN, JSON.readTree("""
				{"definition":{"engine":"k6","script":{"ref":"browse.js"}}}"""), 201);
		for (String name : List.of("k6-bar-1", "k6-bar-2")) {
			ok("POST", "/api/v1/workers/register", WORKER, JSON.readTree("""
					{"name":"%s","kind":"k6","host":"10.0.0.8","maxVus":30}""".formatted(name)), 200);
		}
		try {
			// 1. barrier, partials, saturation note
			String runId = startBarrierRun();
			List<String> ids = workerIds(runId);
			assertEquals(2, ids.size());
			String w1 = "/api/v1/runs/" + runId + "/workers/" + ids.get(0);
			String w2 = "/api/v1/runs/" + runId + "/workers/" + ids.get(1);
			ok("PUT", w1, WORKER, JSON.readTree("{\"status\":\"ready\"}"), 204);
			JsonNode waiting = assignment(ids.get(0));
			assertEquals("ready", waiting.path("status").asString());
			assertTrue(waiting.path("startAt").isNull() || waiting.path("startAt").isMissingNode(), waiting.toString());
			ok("PUT", w2, WORKER, JSON.readTree("{\"status\":\"ready\"}"), 204);
			JsonNode go = assignment(ids.get(0));
			assertFalse(go.path("startAt").isNull() || go.path("startAt").isMissingNode(), go.toString());
			long startsIn = go.path("startsInMillis").asLong();
			assertTrue(startsIn > 0 && startsIn <= 5_000, go.toString());
			assertEquals(go.path("startAt").asString(), assignment(ids.get(1)).path("startAt").asString());
			assertFalse(ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("startAt").isNull());
			ok("PUT", w1, WORKER, JSON.readTree("{\"status\":\"running\"}"), 204);
			ok("PUT", w2, WORKER, JSON.readTree("{\"status\":\"running\"}"), 204);

			String partials = "/api/v1/runs/" + runId + "/results/partials?scope=";
			assertEquals(400, call("POST", partials + "worker:k6-bar-1", WORKER, "{\"metrics\":3}").status());
			assertEquals(400, call("POST", partials + "run", WORKER, partial(60, 1, 2)).status());
			ok("POST", partials + "worker:k6-bar-1", WORKER, partial(60, 10, 20, 30, 40), 200);
			ok("POST", partials + "worker:k6-bar-2", WORKER, partial(60, 1000, 2000), 200);
			// re-upload replaces, it does not add
			ok("POST", partials + "worker:k6-bar-2", WORKER, partial(60, 1000, 2000), 200);
			JsonNode metrics = ok("GET", "/api/v1/runs/" + runId + "/metrics", ADMIN, null, 200).body();
			assertEquals(6, stat(metrics, "http_req_duration", "run", "count"), 0);
			assertEquals(10, stat(metrics, "http_req_duration", "run", "min"), 0);
			assertEquals(2000, stat(metrics, "http_req_duration", "run", "max"), 0);
			assertEquals(3100.0 / 6, stat(metrics, "http_req_duration", "run", "avg"), 1e-9);
			assertEquals(6.0 / 60, stat(metrics, "http_reqs", "run", "rate"), 1e-9);

			ok("PUT", w1, WORKER, JSON.readTree("""
					{"status":"finished","health":{"thresholdsPassed":true,"capacity":{"saturated":true}}}"""), 204);
			ok("PUT", w2, WORKER, JSON.readTree("{\"status\":\"finished\",\"health\":{\"thresholdsPassed\":true}}"),
					204);
			JsonNode done = ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("run");
			assertEquals("passed", done.path("status").asString());
			assertTrue(done.path("statusReason").asString().contains("saturated on [k6-bar-1]"), done.toString());

			// 2. a worker that fails before the start ends the run instead of leaving the others waiting
			runId = startBarrierRun();
			ids = workerIds(runId);
			ok("PUT", "/api/v1/runs/" + runId + "/workers/" + ids.get(0), WORKER,
					JSON.readTree("{\"status\":\"ready\"}"), 204);
			ok("PUT", "/api/v1/runs/" + runId + "/workers/" + ids.get(1), WORKER,
					JSON.readTree("{\"status\":\"failed\",\"health\":{\"error\":\"script\"}}"), 204);
			done = ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("run");
			assertEquals("error", done.path("status").asString());
			assertTrue(done.path("statusReason").asString().contains("before the coordinated start"), done.toString());

			// 3. workers not ready in time
			runId = startBarrierRun();
			ids = workerIds(runId);
			ok("PUT", "/api/v1/runs/" + runId + "/workers/" + ids.get(0), WORKER,
					JSON.readTree("{\"status\":\"ready\"}"), 204);
			jdbc.sql("UPDATE test_run SET started_at = now() - interval '1 hour' WHERE id = :id")
					.param("id", UUID.fromString(runId)).update();
			assertTrue(runService.failRunsNotReadyInTime() >= 1);
			done = ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("run");
			assertEquals("error", done.path("status").asString());
			assertTrue(done.path("statusReason").asString().contains("not ready within"), done.toString());
		}
		finally {
			jdbc.sql("UPDATE worker SET last_heartbeat_at = now() - interval '5 minutes' WHERE name LIKE 'k6-bar-%'")
					.update();
			workerService.markStaleWorkers();
		}
	}

	private String startBarrierRun() throws Exception {
		String runId = ok("POST", "/api/v1/runs", ADMIN, JSON.readTree("""
				{"applicationKey":"bar","environmentKey":"local","profileKey":"load-50",
				 "scenarios":[{"scenarioKey":"browse"}]}"""), 201).body().path("id").asString();
		ok("POST", "/api/v1/runs/" + runId + "/start", ADMIN, null, 200);
		return runId;
	}

	private List<String> workerIds(String runId) throws Exception {
		List<String> ids = new ArrayList<>();
		ok("GET", "/api/v1/runs/" + runId, ADMIN, null, 200).body().path("workers")
				.forEach(w -> ids.add(w.path("workerId").asString()));
		return ids;
	}

	private JsonNode assignment(String workerId) throws Exception {
		return ok("GET", "/api/v1/workers/" + workerId + "/assignments", WORKER, null, 200).body().path(0);
	}

	private static double stat(JsonNode metrics, String key, String scope, String stat) {
		for (JsonNode m : metrics) {
			if (key.equals(m.path("metricKey").asString()) && scope.equals(m.path("scope").asString())
					&& stat.equals(m.path("stat").asString())) {
				return m.path("value").asDouble();
			}
		}
		throw new AssertionError(key + " " + scope + " " + stat + " not in " + metrics);
	}

	private static JsonNode partial(double duration, double... durations) {
		DoubleHistogram h = new DoubleHistogram(3);
		java.util.Arrays.stream(durations).forEach(h::recordValue);
		ByteBuffer buffer = ByteBuffer.allocate(h.getNeededByteBufferCapacity());
		int length = h.encodeIntoCompressedByteBuffer(buffer, Deflater.BEST_COMPRESSION);
		var p = JSON.createObjectNode().put("durationSeconds", duration);
		var list = p.putArray("metrics");
		list.addObject().put("metricKey", "http_req_duration").putNull("scope").put("type", "trend")
				.put("count", durations.length).put("sum", java.util.Arrays.stream(durations).sum())
				.put("min", java.util.Arrays.stream(durations).min().orElseThrow())
				.put("max", java.util.Arrays.stream(durations).max().orElseThrow())
				.put("histogram", Base64.getEncoder().encodeToString(java.util.Arrays.copyOf(buffer.array(), length)));
		list.addObject().put("metricKey", "http_reqs").putNull("scope").put("type", "counter")
				.put("sum", durations.length);
		return p;
	}

	@Test
	void loginPageIsServedAndAdminUiIsProtected() throws Exception {
		Response login = call("GET", "/login", null, null);
		assertEquals(200, login.status());
		var root = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/runs")).build(),
				BodyHandlers.discarding());
		assertTrue(root.statusCode() == 302 || root.statusCode() == 200, "status " + root.statusCode());
		if (root.statusCode() == 302) {
			assertTrue(root.headers().firstValue("Location").orElse("").endsWith("/login"));
		}
	}
}
