package com.iyensoft.loadtest.controlplane.api;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.iyensoft.loadtest.controlplane.domain.EvidencePhase;
import com.iyensoft.loadtest.controlplane.domain.MetricDefinition;
import com.iyensoft.loadtest.controlplane.domain.RunEvidence;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.RunStatus;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.report.CapacityReportRenderer;
import com.iyensoft.loadtest.controlplane.report.HtmlReportRenderer;
import com.iyensoft.loadtest.controlplane.service.CompleteRunInput;
import com.iyensoft.loadtest.controlplane.service.CreateRunInput;
import com.iyensoft.loadtest.controlplane.service.ReportService;
import com.iyensoft.loadtest.controlplane.service.ReportService.Rendered;
import com.iyensoft.loadtest.controlplane.service.ResultService;
import com.iyensoft.loadtest.controlplane.service.ResultService.IngestResult;
import com.iyensoft.loadtest.controlplane.service.RunDetail;
import com.iyensoft.loadtest.controlplane.service.RunService;
import com.iyensoft.loadtest.controlplane.service.RunWorkerUpdate;

import tools.jackson.databind.JsonNode;

@RestController
class RunController {

	private final RunService runs;
	private final ResultService results;
	private final ReportService reports;

	RunController(RunService runs, ResultService results, ReportService reports) {
		this.runs = runs;
		this.results = results;
		this.reports = reports;
	}

	public record AbortInput(String reason) {
	}

	@GetMapping("/api/v1/runs")
	List<RunSummary> list(@RequestParam(name = "applicationKey", required = false) String applicationKey,
			@RequestParam(name = "status", required = false) String status,
			@RequestParam(name = "limit", required = false) Integer limit) {
		return runs.list(applicationKey, status == null ? null : RunStatus.of(status), limit);
	}

	@PostMapping("/api/v1/runs")
	ResponseEntity<RunSummary> create(@RequestBody CreateRunInput in) {
		RunSummary run = runs.create(in);
		return ResponseEntity.created(URI.create("/api/v1/runs/" + run.id())).body(run);
	}

	@GetMapping("/api/v1/runs/{id}")
	RunDetail get(@PathVariable("id") UUID id) {
		return runs.detail(id);
	}

	@PostMapping("/api/v1/runs/{id}/start")
	RunDetail start(@PathVariable("id") UUID id) {
		return runs.start(id);
	}

	@PostMapping("/api/v1/runs/{id}/abort")
	RunSummary abort(@PathVariable("id") UUID id, @RequestBody(required = false) AbortInput in) {
		return runs.abort(id, in == null ? null : in.reason());
	}

	@PostMapping("/api/v1/runs/{id}/complete")
	RunSummary complete(@PathVariable("id") UUID id, @RequestBody CompleteRunInput in) {
		return runs.complete(id, in);
	}

	@PutMapping("/api/v1/runs/{id}/workers/{workerId}")
	ResponseEntity<Void> updateWorker(@PathVariable("id") UUID id, @PathVariable("workerId") UUID workerId,
			@RequestBody RunWorkerUpdate in) {
		runs.updateWorker(id, workerId, in);
		return ResponseEntity.noContent().build();
	}

	// ------------------------------------------------------------------ results

	@GetMapping("/api/v1/metric-definitions")
	List<MetricDefinition> metricDefinitions() {
		return results.definitions();
	}

	@GetMapping("/api/v1/runs/{id}/metrics")
	List<RunMetric> metrics(@PathVariable("id") UUID id) {
		return results.metrics(id);
	}

	@PostMapping("/api/v1/runs/{id}/metrics")
	IngestResult addMetrics(@PathVariable("id") UUID id, @RequestBody List<RunMetric> metrics) {
		return results.addMetrics(id, metrics);
	}

	@PostMapping("/api/v1/runs/{id}/results/k6-summary")
	IngestResult importK6Summary(@PathVariable("id") UUID id,
			@RequestParam(name = "scope", required = false) String scope, @RequestBody JsonNode summary) {
		return results.importK6Summary(id, summary, scope);
	}

	/** One worker's mergeable results; answers the number of run-level ({@code run} scope) metrics re-merged. */
	@PostMapping("/api/v1/runs/{id}/results/partials")
	IngestResult ingestPartial(@PathVariable("id") UUID id, @RequestParam(name = "scope") String scope,
			@RequestBody JsonNode partial) {
		return results.ingestPartial(id, scope, partial);
	}

	@GetMapping("/api/v1/runs/{id}/evidence")
	List<RunEvidence> evidence(@PathVariable("id") UUID id) {
		return results.evidence(id);
	}

	@PutMapping("/api/v1/runs/{id}/evidence/{phase}")
	RunEvidence putEvidence(@PathVariable("id") UUID id, @PathVariable("phase") String phase,
			@RequestBody JsonNode payload) {
		return results.putEvidence(id, EvidencePhase.of(phase), payload);
	}

	// ------------------------------------------------------------------ reports

	@GetMapping(path = "/api/v1/runs/{id}/report", produces = MediaType.APPLICATION_JSON_VALUE)
	ResponseEntity<String> report(@PathVariable("id") UUID id,
			@RequestParam(name = "baseline", required = false) String baseline,
			@RequestParam(name = "targetUsers", required = false) Integer targetUsers) {
		Rendered r = reports.render(id, new ReportService.Request(baseline, targetUsers), ReportService.JSON);
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(r.content());
	}

	@GetMapping(path = "/api/v1/runs/{id}/report.html", produces = MediaType.TEXT_HTML_VALUE)
	ResponseEntity<String> reportHtml(@PathVariable("id") UUID id,
			@RequestParam(name = "baseline", required = false) String baseline,
			@RequestParam(name = "targetUsers", required = false) Integer targetUsers,
			@RequestParam(name = "download", required = false) boolean download) {
		Rendered r = reports.render(id, new ReportService.Request(baseline, targetUsers), ReportService.HTML);
		ResponseEntity.BodyBuilder b = ResponseEntity.ok()
				.contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
				.header("Content-Security-Policy", HtmlReportRenderer.CONTENT_SECURITY_POLICY)
				.header("X-Content-Type-Options", "nosniff").header(HttpHeaders.CACHE_CONTROL, "no-store");
		if (download) {
			b.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
					.filename("run-" + runs.get(id).runNumber() + "-report.html").build().toString());
		}
		return b.body(r.content());
	}

	/** Regenerates and stores the default report of a finished run. */
	@PostMapping(path = "/api/v1/runs/{id}/report", produces = MediaType.APPLICATION_JSON_VALUE)
	ResponseEntity<String> regenerateReport(@PathVariable("id") UUID id) {
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(reports.regenerate(id).content());
	}

	// ------------------------------------------------------------------ capacity report

	@GetMapping(path = "/api/v1/capacity-report", produces = MediaType.APPLICATION_JSON_VALUE)
	ResponseEntity<JsonNode> capacityReport(@RequestParam("runs") List<UUID> runIds,
			@RequestParam(name = "stages", required = false) List<Integer> stages,
			@RequestParam(name = "negativeControl", required = false) UUID negativeControl,
			@RequestParam(name = "sharedHost", required = false) boolean sharedHost) {
		return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(reports.capacity(runIds, stages, negativeControl, sharedHost));
	}

	@GetMapping(path = "/api/v1/capacity-report.html", produces = MediaType.TEXT_HTML_VALUE)
	ResponseEntity<String> capacityReportHtml(@RequestParam("runs") List<UUID> runIds,
			@RequestParam(name = "stages", required = false) List<Integer> stages,
			@RequestParam(name = "negativeControl", required = false) UUID negativeControl,
			@RequestParam(name = "sharedHost", required = false) boolean sharedHost) {
		String html = CapacityReportRenderer.render(reports.capacity(runIds, stages, negativeControl, sharedHost));
		return ResponseEntity.ok().contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
				.header("Content-Security-Policy", HtmlReportRenderer.CONTENT_SECURITY_POLICY)
				.header("X-Content-Type-Options", "nosniff").header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(html);
	}

	@GetMapping("/api/v1/runs/{id}/export")
	ResponseEntity<JsonNode> export(@PathVariable("id") UUID id) {
		return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
				.filename("run-" + runs.get(id).runNumber() + "-export.json").build().toString())
				.body(reports.export(id));
	}

	@GetMapping(path = "/api/v1/runs/{id}/metrics.csv", produces = "text/csv")
	ResponseEntity<String> metricsCsv(@PathVariable("id") UUID id) {
		return ResponseEntity.ok().contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename("run-" + runs.get(id).runNumber() + "-metrics.csv").build().toString())
				.body(reports.metricsCsv(id));
	}
}
