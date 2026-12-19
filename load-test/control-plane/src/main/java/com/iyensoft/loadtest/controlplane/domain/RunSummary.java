package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

/** List view of a run, joined with its application, environment and profile keys. */
public record RunSummary(UUID id, long runNumber, String applicationKey, String environmentKey, String profileKey,
		String label, RunStatus status, String statusReason, int peakVus, String requestedBy, Instant createdAt,
		Instant startedAt, Instant finishedAt) {
}
