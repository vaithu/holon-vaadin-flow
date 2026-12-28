package com.iyensoft.loadtest.worker.core;

import java.util.UUID;

import tools.jackson.databind.JsonNode;

/** A load engine a {@link WorkerAgent} runs assignments with (k6 processes, Playwright browsers, ...). */
public interface Engine {

	/** How the assignment ended. */
	enum Outcome {
		PASSED, THRESHOLDS_FAILED, FAILED, ABORTED
	}

	/** The worker's current view of an assignment. */
	@FunctionalInterface
	interface AssignmentLookup {
		/**
		 * @return the assignment as the control plane reports it now, or {@code null} once the run is no longer
		 *         assigned to this worker (aborted, completed or the worker declared lost)
		 */
		JsonNode current();
	}

	/** Worker kind registered with the control plane: {@code k6} or {@code playwright}. */
	String kind();

	/** Version of the underlying tool, reported at registration and in heartbeats. */
	String toolVersion();

	/**
	 * Runs this worker's share of a run and reports its state ({@code running}, then {@code finished} or
	 * {@code failed}) to the control plane.
	 *
	 * @param lookup checked while the test runs (no assignment means stop) and, on the evidence worker, until the
	 *               other workers have finished
	 */
	Outcome execute(UUID workerId, JsonNode assignment, AssignmentLookup lookup) throws InterruptedException;

	/** Load of this generator during a run (CPU, memory, engine statistics) for heartbeats; {@code null} if idle. */
	default JsonNode liveStats() {
		return null;
	}
}
