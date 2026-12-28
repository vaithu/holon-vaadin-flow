package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

/** One worker's share of a run: assigned VUs, progress and load-generator health. */
public record RunWorker(UUID workerId, String workerName, WorkerKind kind, int assignedVus, RunWorkerStatus status,
		JsonNode health, Instant startedAt, Instant finishedAt) {
}
