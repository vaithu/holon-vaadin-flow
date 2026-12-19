package com.iyensoft.loadtest.controlplane.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WorkerHealthMonitor {

	private final WorkerService workers;
	private final RunService runs;

	public WorkerHealthMonitor(WorkerService workers, RunService runs) {
		this.workers = workers;
		this.runs = runs;
	}

	@Scheduled(fixedDelayString = "${loadtest.workers.health-check-interval-ms:10000}",
			initialDelayString = "${loadtest.workers.health-check-interval-ms:10000}")
	public void check() {
		workers.markStaleWorkers();
		runs.failRunsNotReadyInTime();
	}
}
