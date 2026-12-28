package com.iyensoft.loadtest.controlplane.service;

import java.time.Instant;
import java.util.UUID;

import com.iyensoft.loadtest.controlplane.domain.RunWorkerStatus;
import com.iyensoft.loadtest.controlplane.domain.WorkerKind;

import tools.jackson.databind.JsonNode;

/**
 * Work handed to a worker: its share of virtual users, the run's configuration snapshot and its slice of the
 * engine's load.
 *
 * @param engine                   engine this worker runs (its scenarios are those with the same engine)
 * @param engineVus                virtual users of the whole engine across all its workers; scale the workload
 *                                 profile to this before applying the execution segment
 * @param executionSegment         k6 {@code --execution-segment}, e.g. {@code 0:1/2}
 * @param executionSegmentSequence k6 {@code --execution-segment-sequence}, e.g. {@code 0,1/2,1}
 * @param workerIndex              0-based position of this worker among the engine's workers
 * @param captureEvidence          true for exactly one worker of the run, which captures the before/after
 *                                 evidence snapshots
 * @param status                   this worker's state in the run; {@code running} on a freshly started worker
 *                                 means its earlier k6 process was lost
 * @param otherWorkersActive       workers of the run (any engine) other than this one that have not finished or
 *                                 failed; the evidence worker waits for 0 before its "after" snapshot
 * @param startAt                  coordinated start, set once every worker of the run reported {@code ready};
 *                                 null until then
 * @param startsInMillis           time from this answer to {@code startAt} on the control plane's clock (negative
 *                                 once passed); workers wait this long rather than compare clocks across hosts
 */
public record Assignment(UUID runId, long runNumber, int assignedVus, JsonNode configuration, WorkerKind engine,
		int engineVus, String executionSegment, String executionSegmentSequence, int workerIndex, int workerCount,
		boolean captureEvidence, RunWorkerStatus status, int otherWorkersActive, Instant startAt,
		Long startsInMillis) {
}
