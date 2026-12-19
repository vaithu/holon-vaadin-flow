package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

/**
 * A test run. {@code configuration} is the fully resolved snapshot taken at creation time, so later edits to
 * environments, profiles or scenarios never change what a historical run means.
 *
 * @param startedAt when the run was started and workers were allocated
 * @param startAt   the coordinated moment every worker begins load; set once all workers are ready
 */
public record TestRun(UUID id, long runNumber, UUID environmentId, UUID workloadProfileId, String label,
		JsonNode configuration, RunStatus status, String statusReason, String requestedBy, Instant createdAt,
		Instant startedAt, Instant finishedAt, Instant startAt) {
}
