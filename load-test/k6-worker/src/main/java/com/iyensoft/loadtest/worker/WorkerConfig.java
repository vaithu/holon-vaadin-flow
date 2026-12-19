package com.iyensoft.loadtest.worker;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import com.iyensoft.loadtest.worker.core.WorkerSettings;

/**
 * k6 worker settings: the shared {@link WorkerSettings} (default {@code WORKER_MAX_VUS} 500) plus
 *
 * <pre>
 * WORKER_K6_BINARY          k6 executable (default k6)
 * WORKER_K6_OUT             optional k6 output, e.g. experimental-prometheus-rw (K6_PROMETHEUS_RW_* pass through);
 *                           k6 always also streams JSON samples to the worker for mergeable run-level results
 * </pre>
 *
 * The worker password is never passed on to k6.
 */
public record WorkerConfig(URI controlPlane, String user, String password, String name, String host, int maxVus,
		String k6Binary, Path workDir, String k6Out, Path secretsDir, Duration heartbeat, Duration poll,
		Duration evidenceWait, double cpuSaturation) {

	public WorkerConfig(URI controlPlane, String user, String password, String name, String host, int maxVus,
			String k6Binary, Path workDir, String k6Out, Path secretsDir, Duration heartbeat, Duration poll,
			Duration evidenceWait) {
		this(controlPlane, user, password, name, host, maxVus, k6Binary, workDir, k6Out, secretsDir, heartbeat, poll,
				evidenceWait, WorkerSettings.DEFAULT_CPU_SATURATION);
	}

	/** Environment variables of the worker itself; they are removed from the k6 process environment. */
	public static final String PREFIX = WorkerSettings.PREFIX;

	@Override
	public String toString() {
		return "WorkerConfig[controlPlane=" + controlPlane + ", user=" + user + ", name=" + name + ", host=" + host
				+ ", maxVus=" + maxVus + ", k6Binary=" + k6Binary + ", workDir=" + workDir + ", k6Out=" + k6Out
				+ ", secretsDir=" + secretsDir + ", heartbeat=" + heartbeat + ", poll=" + poll + ", evidenceWait="
				+ evidenceWait + ", cpuSaturation=" + cpuSaturation + "]";
	}

	public WorkerSettings settings() {
		return new WorkerSettings(controlPlane, user, password, name, host, maxVus, workDir, secretsDir, heartbeat,
				poll, evidenceWait, cpuSaturation);
	}

	public static WorkerConfig fromEnvironment(Map<String, String> env) {
		WorkerSettings s = WorkerSettings.fromEnvironment(env, 500, "k6-worker");
		return new WorkerConfig(s.controlPlane(), s.user(), s.password(), s.name(), s.host(), s.maxVus(),
				env.getOrDefault("WORKER_K6_BINARY", "k6"), s.workDir(), WorkerSettings.blankToNull(env.get("WORKER_K6_OUT")),
				s.secretsDir(), s.heartbeat(), s.poll(), s.evidenceWait(), s.cpuSaturation());
	}
}