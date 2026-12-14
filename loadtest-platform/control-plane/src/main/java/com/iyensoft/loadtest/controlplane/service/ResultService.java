package com.iyensoft.loadtest.controlplane.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.definition.K6SummaryImporter;
import com.iyensoft.loadtest.controlplane.definition.PartialMerger;
import com.iyensoft.loadtest.controlplane.definition.SecretScanner;
import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.EvidencePhase;
import com.iyensoft.loadtest.controlplane.domain.MetricDefinition;
import com.iyensoft.loadtest.controlplane.domain.RunEvidence;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.RunStatus;
import com.iyensoft.loadtest.controlplane.domain.TestRun;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.store.ReportStore;
import com.iyensoft.loadtest.controlplane.store.ResultStore;
import com.iyensoft.loadtest.controlplane.store.RunStore;

import tools.jackson.databind.JsonNode;

/** Result persistence: normalised metrics (spec section 11) and before/after evidence. */
@Service
@Transactional
public class ResultService {

	private static final Set<String> STATS = Set.of("avg", "min", "med", "p90", "p95", "p99", "max", "count", "rate",
			"value", "delta");

	private final RunService runs;
	private final ResultStore store;
	private final RunStore runStore;
	private final ReportStore reports;

	public ResultService(RunService runs, ResultStore store, RunStore runStore, ReportStore reports) {
		this.runs = runs;
		this.store = store;
		this.runStore = runStore;
		this.reports = reports;
	}

	public record IngestResult(int stored, List<String> ignored) {
	}

	@Transactional(readOnly = true)
	public List<MetricDefinition> definitions() {
		return store.findDefinitions();
	}

	@Transactional(readOnly = true)
	public List<RunMetric> metrics(UUID runId) {
		runs.get(runId);
		return store.findMetrics(runId);
	}

	public IngestResult addMetrics(UUID runId, List<RunMetric> metrics) {
		requireStarted(runId);
		if (metrics == null || metrics.isEmpty()) {
			throw new ValidationException("at least one metric is required");
		}
		Set<String> known = store.metricKeys();
		List<String> errors = new ArrayList<>();
		for (int i = 0; i < metrics.size(); i++) {
			RunMetric m = metrics.get(i);
			String at = "[" + i + "]";
			if (m == null) {
				errors.add(at + " is null");
				continue;
			}
			if (m.metricKey() == null || !known.contains(m.metricKey())) {
				errors.add(at + ".metricKey '" + m.metricKey() + "' is not a defined metric");
			}
			if (m.scope() == null || m.scope().isBlank() || m.scope().length() > 200) {
				errors.add(at + ".scope is required (max 200 characters)");
			}
			if (!STATS.contains(m.stat())) {
				errors.add(at + ".stat must be one of " + STATS);
			}
			if (!Double.isFinite(m.value())) {
				errors.add(at + ".value must be a finite number");
			}
		}
		ValidationException.throwIfAny(errors);
		store.upsertMetrics(runId, metrics);
		reports.invalidate(runId);
		return new IngestResult(metrics.size(), List.of());
	}

	/**
	 * Stores one worker's mergeable results and re-merges every worker's partial of the run into scope {@code run}
	 * metrics (see {@link PartialMerger}). The run row is locked so that concurrent uploads each see the others.
	 *
	 * @param scope the uploading worker, {@code worker:<name>}
	 */
	public IngestResult ingestPartial(UUID runId, String scope, JsonNode partial) {
		requireStarted(runId);
		if (scope == null || !scope.startsWith("worker:") || scope.length() > 200) {
			throw new ValidationException("scope must be worker:<name> (max 200 characters)");
		}
		ValidationException.throwIfAny(PartialMerger.validate(partial));
		runStore.lock(runId);
		store.upsertPartial(runId, scope, partial);
		List<RunMetric> merged = PartialMerger.merge(store.findPartials(runId), store.metricKeys());
		store.upsertMetrics(runId, merged);
		reports.invalidate(runId);
		return new IngestResult(merged.size(), List.of());
	}

	/** Imports a k6 end-of-test summary; metrics without a definition are reported back, not stored. */
	public IngestResult importK6Summary(UUID runId, JsonNode summary, String scope) {
		requireStarted(runId);
		if (summary == null || !summary.isObject() || !summary.has("metrics")) {
			throw new ValidationException("body must be a k6 summary with a 'metrics' object");
		}
		String s = scope == null || scope.isBlank() ? "run" : scope;
		if (s.length() > 200) {
			throw new ValidationException("scope must be at most 200 characters");
		}
		K6SummaryImporter.ImportResult result = K6SummaryImporter.toMetrics(summary, store.metricKeys(), s);
		store.upsertMetrics(runId, result.metrics());
		reports.invalidate(runId);
		return new IngestResult(result.metrics().size(), result.ignored());
	}

	@Transactional(readOnly = true)
	public List<RunEvidence> evidence(UUID runId) {
		runs.get(runId);
		return store.findEvidence(runId);
	}

	public RunEvidence putEvidence(UUID runId, EvidencePhase phase, JsonNode payload) {
		TestRun run = runs.get(runId);
		if (phase == EvidencePhase.AFTER && run.status() == RunStatus.PENDING) {
			throw new ConflictException("'after' evidence needs a started run");
		}
		if (payload == null || !payload.isObject()) {
			throw new ValidationException("evidence payload must be a JSON object");
		}
		ValidationException.throwIfAny(SecretScanner.scan(payload));
		RunEvidence stored = store.upsertEvidence(runId, phase, payload);
		reports.invalidate(runId);
		return stored;
	}

	private void requireStarted(UUID runId) {
		TestRun run = runs.get(runId);
		if (run.status() == RunStatus.PENDING) {
			throw new ConflictException("run #" + run.runNumber() + " has not started; no metrics yet");
		}
	}
}
