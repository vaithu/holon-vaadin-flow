package com.iyensoft.loadtest.controlplane.service;

import java.time.Instant;
import java.util.List;

import com.iyensoft.loadtest.controlplane.domain.RunEvidence;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.domain.RunWorker;

import tools.jackson.databind.JsonNode;

/**
 * A run with its immutable configuration snapshot, worker assignments and evidence.
 *
 * @param startAt coordinated start of load on every worker; null until all workers were ready
 */
public record RunDetail(RunSummary run, JsonNode configuration, List<RunWorker> workers, List<RunEvidence> evidence,
		Instant startAt) {
}
