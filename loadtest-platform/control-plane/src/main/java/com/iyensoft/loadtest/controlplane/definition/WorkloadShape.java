package com.iyensoft.loadtest.controlplane.definition;

/**
 * What a workload profile demands: the k6 executor, the peak number of concurrently active virtual users
 * (used for worker allocation), the planned duration excluding graceful stop, and the default number of real
 * browser users that run Playwright scenarios next to the protocol-level load.
 */
public record WorkloadShape(String executor, int peakVus, long durationSeconds, int browserUsers) {
}
