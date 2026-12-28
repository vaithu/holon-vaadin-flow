package com.iyensoft.loadtest.controlplane.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.domain.EvidencePhase;
import com.iyensoft.loadtest.controlplane.domain.MetricDefinition;
import com.iyensoft.loadtest.controlplane.domain.RunEvidence;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.TestRun;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.report.CapacityReport;
import com.iyensoft.loadtest.controlplane.report.HtmlReportRenderer;
import com.iyensoft.loadtest.controlplane.report.ReportBuilder;
import com.iyensoft.loadtest.controlplane.report.ReportData;
import com.iyensoft.loadtest.controlplane.report.ReportOptions;
import com.iyensoft.loadtest.controlplane.report.RunComparison;
import com.iyensoft.loadtest.controlplane.store.ReportStore;
import com.iyensoft.loadtest.controlplane.store.ReportStore.StoredReport;
import com.iyensoft.loadtest.controlplane.store.ResultStore;
import com.iyensoft.loadtest.controlplane.store.RunStore;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Run reports (spec section 14): JSON and HTML, a historical comparison against a baseline run, and raw result
 * exports. Reports of finished runs generated with default settings are stored and served until the run's results
 * change; any other request is generated on the fly.
 */
@Service
@Transactional
public class ReportService {

	public static final String JSON = "json";
	public static final String HTML = "html";
	/** How many earlier runs are searched for an automatic baseline. */
	static final int BASELINE_SEARCH = 50;

	private final RunService runs;
	private final RunStore runStore;
	private final ResultStore results;
	private final ReportStore reports;
	private final JsonMapper json;
	private final ReportOptions defaults;
	private final Clock clock;

	@Autowired
	public ReportService(RunService runs, RunStore runStore, ResultStore results, ReportStore reports, JsonMapper json,
			@Value("${loadtest.reports.target-users:10000}") int targetUsers,
			@Value("${loadtest.reports.regression-tolerance:0.10}") double regressionTolerance) {
		this(runs, runStore, results, reports, json, new ReportOptions(targetUsers, regressionTolerance),
				Clock.systemUTC());
	}

	ReportService(RunService runs, RunStore runStore, ResultStore results, ReportStore reports, JsonMapper json,
			ReportOptions defaults, Clock clock) {
		this.runs = runs;
		this.runStore = runStore;
		this.results = results;
		this.reports = reports;
		this.json = json;
		this.defaults = defaults;
		this.clock = clock;
	}

	/**
	 * How to choose the baseline: {@code null} or blank selects the newest earlier passed run in the same environment
	 * with the same scenarios (preferring the same workload profile); {@code none} disables the comparison; otherwise
	 * a run id.
	 */
	public record Request(String baseline, Integer targetUsers) {

		public static final Request DEFAULT = new Request(null, null);

		boolean isDefault() {
			return (baseline == null || baseline.isBlank()) && targetUsers == null;
		}
	}

	public record Rendered(String content, boolean stored, boolean provisional, UUID baselineRunId) {
	}

	public JsonNode json(UUID runId, Request request) {
		return json.readTree(render(runId, request, JSON).content());
	}

	public Rendered render(UUID runId, Request request, String format) {
		TestRun run = runs.get(runId);
		Request r = request == null ? Request.DEFAULT : request;
		boolean cacheable = r.isDefault() && run.status().terminal();
		if (cacheable) {
			Optional<StoredReport> stored = reports.find(runId, format);
			if (stored.isPresent()) {
				return new Rendered(stored.get().content(), true, false, stored.get().baselineRunId());
			}
		}
		Generated g = generate(run, r);
		if (cacheable) {
			store(run, g);
		}
		return new Rendered(HTML.equals(format) ? g.html() : g.jsonText(), cacheable, !run.status().terminal(),
				g.baselineRunId());
	}

	/** Regenerates and stores the default report of a finished run, e.g. after thresholds or code changed. */
	public Rendered regenerate(UUID runId) {
		TestRun run = runs.get(runId);
		Generated g = generate(run, Request.DEFAULT);
		boolean terminal = run.status().terminal();
		if (terminal) {
			reports.invalidate(runId);
			store(run, g);
		}
		return new Rendered(g.jsonText(), terminal, !terminal, g.baselineRunId());
	}

	// ------------------------------------------------------------------ capacity

	/** Upper bound on runs per capacity report; each run's report is generated or loaded. */
	public static final int CAPACITY_MAX_RUNS = 50;

	/**
	 * The final capacity report over finished runs (spec section 15): per-stage checks, the verified capacity and the
	 * result of an optional negative-control run. Runs' default reports are generated and stored if not cached yet.
	 */
	public ObjectNode capacity(List<UUID> runIds, List<Integer> stages, UUID negativeControl, boolean sharedHost) {
		if (runIds == null || runIds.isEmpty() || runIds.size() > CAPACITY_MAX_RUNS) {
			throw new ValidationException("runs must list 1 to " + CAPACITY_MAX_RUNS + " run ids");
		}
		List<Integer> s = stages == null || stages.isEmpty() ? CapacityReport.DEFAULT_STAGES : stages;
		if (s.size() > 20 || s.stream().anyMatch(v -> v == null || v < 1 || v > 10_000_000)) {
			throw new ValidationException("stages must be 1 to 20 user counts between 1 and 10000000");
		}
		if (negativeControl != null && runIds.contains(negativeControl)) {
			throw new ValidationException("the negative-control run must not also be listed in runs");
		}
		List<JsonNode> reports = runIds.stream().distinct().map(this::finishedReport).toList();
		JsonNode control = negativeControl == null ? null : finishedReport(negativeControl);
		return new CapacityReport(json).build(reports, control, new CapacityReport.Options(s, sharedHost),
				Instant.now(clock));
	}

	private JsonNode finishedReport(UUID runId) {
		TestRun run = runs.get(runId);
		if (!run.status().terminal()) {
			throw new ValidationException("run #" + run.runNumber() + " has not finished");
		}
		return json(runId, Request.DEFAULT);
	}

	// ------------------------------------------------------------------ exports

	/** Everything stored for a run, unprocessed: configuration, workers, metrics, partials and evidence. */
	@Transactional(readOnly = true)
	public ObjectNode export(UUID runId) {
		RunDetail detail = runs.detail(runId);
		List<RunMetric> metrics = results.findMetrics(runId);
		Set<String> used = metrics.stream().map(RunMetric::metricKey).collect(Collectors.toSet());
		ObjectNode root = json.createObjectNode();
		root.put("exportFormatVersion", 1);
		root.put("exportedAt", Instant.now(clock).toString());
		root.set("run", json.valueToTree(detail.run()));
		root.set("configuration", detail.configuration());
		root.set("workers", json.valueToTree(detail.workers()));
		root.set("evidence", json.valueToTree(detail.evidence()));
		root.set("metrics", json.valueToTree(metrics));
		root.set("metricDefinitions", json.valueToTree(
				results.findDefinitions().stream().filter(d -> used.contains(d.key())).toList()));
		ArrayNode partials = root.putArray("partials");
		results.findPartials(runId).forEach(partials::add);
		return root;
	}

	/** Stored metrics as CSV: {@code metric_key,scope,stat,value,unit}. */
	@Transactional(readOnly = true)
	public String metricsCsv(UUID runId) {
		runs.get(runId);
		Map<String, String> units = results.findDefinitions().stream()
				.collect(Collectors.toMap(MetricDefinition::key, MetricDefinition::unit));
		StringBuilder b = new StringBuilder("metric_key,scope,stat,value,unit\r\n");
		for (RunMetric m : results.findMetrics(runId)) {
			b.append(csv(m.metricKey())).append(',').append(csv(m.scope())).append(',').append(csv(m.stat()))
					.append(',').append(m.value()).append(',').append(csv(units.getOrDefault(m.metricKey(), "")))
					.append("\r\n");
		}
		return b.toString();
	}

	/**
	 * Quotes a CSV field and neutralises spreadsheet formula prefixes, since scopes carry worker and step names.
	 */
	static String csv(String s) {
		String v = s == null ? "" : s;
		if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
			v = "'" + v;
		}
		return '"' + v.replace("\"", "\"\"") + '"';
	}

	// ------------------------------------------------------------------ generation

	private record Generated(ObjectNode report, String jsonText, String html, UUID baselineRunId,
			ReportOptions options) {
	}

	private Generated generate(TestRun run, Request r) {
		ReportOptions options = r.targetUsers() == null ? defaults
				: new ReportOptions(validTargetUsers(r.targetUsers()), defaults.regressionTolerance());
		Map<String, MetricDefinition> definitions = results.findDefinitions().stream()
				.collect(Collectors.toMap(MetricDefinition::key, Function.identity()));
		ReportData data = load(run, definitions);
		TestRun baseline = baseline(run, r.baseline());
		ReportData baselineData = baseline == null ? null : load(baseline, definitions);
		ObjectNode report = new ReportBuilder(json).build(data, baselineData, options, Instant.now(clock));
		return new Generated(report, json.writeValueAsString(report), HtmlReportRenderer.render(report),
				baseline == null ? null : baseline.id(), options);
	}

	private void store(TestRun run, Generated g) {
		ObjectNode opts = json.createObjectNode().put("targetUsers", g.options().targetUsers())
				.put("regressionTolerance", g.options().regressionTolerance());
		reports.save(run.id(), JSON, g.jsonText(), g.baselineRunId(), opts);
		reports.save(run.id(), HTML, g.html(), g.baselineRunId(), opts);
		JsonNode comparison = g.report().get("comparison");
		if (g.baselineRunId() != null && comparison != null && !comparison.isNull()) {
			reports.saveComparison(g.baselineRunId(), run.id(), comparison);
		}
	}

	private ReportData load(TestRun run, Map<String, MetricDefinition> definitions) {
		List<RunEvidence> evidence = results.findEvidence(run.id());
		RunEvidence before = evidence.stream().filter(e -> e.phase() == EvidencePhase.BEFORE).findFirst().orElse(null);
		RunEvidence after = evidence.stream().filter(e -> e.phase() == EvidencePhase.AFTER).findFirst().orElse(null);
		return new ReportData(runStore.findSummary(run.id()).orElseThrow(), run.configuration(),
				runStore.findWorkers(run.id()), results.findMetrics(run.id()),
				before == null ? null : before.payload(), before == null ? null : before.capturedAt(),
				after == null ? null : after.payload(), after == null ? null : after.capturedAt(), definitions);
	}

	TestRun baseline(TestRun run, String requested) {
		if (requested != null && !requested.isBlank()) {
			if ("none".equalsIgnoreCase(requested.strip())) {
				return null;
			}
			UUID id;
			try {
				id = UUID.fromString(requested.strip());
			} catch (IllegalArgumentException e) {
				throw new ValidationException("baseline must be a run id or 'none'");
			}
			if (id.equals(run.id())) {
				throw new ValidationException("a run cannot be its own baseline");
			}
			TestRun b = runs.get(id);
			if (!b.status().terminal()) {
				throw new ValidationException("baseline run #" + b.runNumber() + " has not finished");
			}
			return b;
		}
		List<TestRun> candidates = runStore.findEarlierPassed(run.environmentId(), run.runNumber(), BASELINE_SEARCH);
		String scenarios = RunComparison.scenarios(run.configuration());
		List<TestRun> sameScenarios = candidates.stream()
				.filter(c -> RunComparison.scenarios(c.configuration()).equals(scenarios)).toList();
		return sameScenarios.stream().filter(c -> Objects.equals(c.workloadProfileId(), run.workloadProfileId()))
				.findFirst().orElse(sameScenarios.isEmpty() ? null : sameScenarios.get(0));
	}

	private static int validTargetUsers(int targetUsers) {
		if (targetUsers < 1 || targetUsers > 10_000_000) {
			throw new ValidationException("targetUsers must be between 1 and 10000000");
		}
		return targetUsers;
	}
}
