package com.iyensoft.loadtest.controlplane.report;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.iyensoft.loadtest.controlplane.domain.MetricDefinition;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.domain.RunWorker;

import tools.jackson.databind.JsonNode;

/**
 * Everything measured for one run, as stored by the control plane. Reports, findings and comparisons are pure
 * functions of this record, so they can be regenerated at any time and unit tested without a database.
 *
 * @param evidenceBefore the {@code before} evidence payload, or {@code null} if none was captured
 * @param evidenceAfter the {@code after} evidence payload, or {@code null} if none was captured
 */
public record ReportData(RunSummary run, JsonNode configuration, List<RunWorker> workers, List<RunMetric> metrics,
		JsonNode evidenceBefore, Instant evidenceBeforeAt, JsonNode evidenceAfter, Instant evidenceAfterAt,
		Map<String, MetricDefinition> definitions) {

	public ReportData {
		workers = workers == null ? List.of() : List.copyOf(workers);
		metrics = metrics == null ? List.of() : List.copyOf(metrics);
		definitions = definitions == null ? Map.of() : Map.copyOf(definitions);
	}

	public MetricIndex index() {
		return new MetricIndex(metrics);
	}

	public EvidenceDelta evidence() {
		return new EvidenceDelta(evidenceBefore, evidenceAfter);
	}

	/** Wall-clock span between the evidence snapshots, else the run's start to finish; {@code null} if unknown. */
	public Duration measuredDuration() {
		if (evidenceBeforeAt != null && evidenceAfterAt != null && evidenceAfterAt.isAfter(evidenceBeforeAt)) {
			return Duration.between(evidenceBeforeAt, evidenceAfterAt);
		}
		if (run.startedAt() != null && run.finishedAt() != null && run.finishedAt().isAfter(run.startedAt())) {
			return Duration.between(run.startedAt(), run.finishedAt());
		}
		return null;
	}
}
