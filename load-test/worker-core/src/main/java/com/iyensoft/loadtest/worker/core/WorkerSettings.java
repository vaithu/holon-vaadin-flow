package com.iyensoft.loadtest.worker.core;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/**
 * Settings every worker shares, read from environment variables so that containers need no config file. The worker
 * password is read from {@code WORKER_PASSWORD_FILE} (e.g. a Docker secret) or {@code WORKER_PASSWORD}; it is never
 * logged and never handed to the load engine or to scenario code.
 *
 * <pre>
 * WORKER_CONTROL_PLANE_URL  control plane base URL (required), e.g. http://control-plane:8090
 * WORKER_USER               API user with the WORKER role (default worker)
 * WORKER_PASSWORD[_FILE]    its password (required)
 * WORKER_NAME               unique worker name (default host name)
 * WORKER_HOST               host reported to the control plane (default host name)
 * WORKER_MAX_VUS            most virtual users this worker accepts (default depends on the engine)
 * WORKER_WORK_DIR           run working directories (default ./work)
 * WORKER_SECRETS_DIR        directory of docker-secret: references (default /run/secrets)
 * WORKER_HEARTBEAT_SECONDS  heartbeat interval (default 10)
 * WORKER_POLL_SECONDS       assignment poll interval (default 5)
 * WORKER_EVIDENCE_WAIT_SECONDS  longest wait of the evidence worker for the other workers to finish before the
 *                           "after" snapshot (default 600)
 * WORKER_CPU_SATURATION     CPU share (p90 over the run) above which this generator is reported saturated
 *                           (default 0.85)
 * </pre>
 */
public record WorkerSettings(URI controlPlane, String user, String password, String name, String host, int maxVus,
		Path workDir, Path secretsDir, Duration heartbeat, Duration poll, Duration evidenceWait, double cpuSaturation) {

	/** Environment variables of the worker itself; they never reach the load engine or scenario code. */
	public static final String PREFIX = "WORKER_";

	public static final double DEFAULT_CPU_SATURATION = 0.85;

	public WorkerSettings(URI controlPlane, String user, String password, String name, String host, int maxVus,
			Path workDir, Path secretsDir, Duration heartbeat, Duration poll, Duration evidenceWait) {
		this(controlPlane, user, password, name, host, maxVus, workDir, secretsDir, heartbeat, poll, evidenceWait,
				DEFAULT_CPU_SATURATION);
	}

	@Override
	public String toString() {
		return "WorkerSettings[controlPlane=" + controlPlane + ", user=" + user + ", name=" + name + ", host=" + host
				+ ", maxVus=" + maxVus + ", workDir=" + workDir + ", secretsDir=" + secretsDir + ", heartbeat="
				+ heartbeat + ", poll=" + poll + ", evidenceWait=" + evidenceWait + ", cpuSaturation=" + cpuSaturation
				+ "]";
	}

	public static WorkerSettings fromEnvironment(Map<String, String> env, int defaultMaxVus, String fallbackName) {
		String url = require(env, "WORKER_CONTROL_PLANE_URL");
		String password = env.get("WORKER_PASSWORD_FILE") != null
				? readFile(Path.of(env.get("WORKER_PASSWORD_FILE")))
				: require(env, "WORKER_PASSWORD");
		String hostName = hostName(fallbackName);
		return new WorkerSettings(URI.create(url.endsWith("/") ? url.substring(0, url.length() - 1) : url),
				env.getOrDefault("WORKER_USER", "worker"), password, env.getOrDefault("WORKER_NAME", hostName),
				env.getOrDefault("WORKER_HOST", hostName),
				Integer.parseInt(env.getOrDefault("WORKER_MAX_VUS", Integer.toString(defaultMaxVus))),
				Path.of(env.getOrDefault("WORKER_WORK_DIR", "work")),
				Path.of(env.getOrDefault("WORKER_SECRETS_DIR", "/run/secrets")),
				Duration.ofSeconds(Long.parseLong(env.getOrDefault("WORKER_HEARTBEAT_SECONDS", "10"))),
				Duration.ofSeconds(Long.parseLong(env.getOrDefault("WORKER_POLL_SECONDS", "5"))),
				Duration.ofSeconds(Long.parseLong(env.getOrDefault("WORKER_EVIDENCE_WAIT_SECONDS", "600"))),
				cpuSaturation(env.get("WORKER_CPU_SATURATION")));
	}

	static double cpuSaturation(String value) {
		if (value == null || value.isBlank()) {
			return DEFAULT_CPU_SATURATION;
		}
		double v = Double.parseDouble(value.strip());
		if (!(v > 0 && v <= 1)) {
			throw new IllegalStateException("WORKER_CPU_SATURATION must be in (0, 1], e.g. 0.85");
		}
		return v;
	}

	public static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value;
	}

	private static String require(Map<String, String> env, String name) {
		String value = env.get(name);
		if (value == null || value.isBlank()) {
			throw new IllegalStateException(name + " is required");
		}
		return value;
	}

	private static String readFile(Path file) {
		try {
			return Files.readString(file, StandardCharsets.UTF_8).strip();
		}
		catch (IOException e) {
			throw new IllegalStateException("cannot read " + file, e);
		}
	}

	private static String hostName(String fallback) {
		try {
			return InetAddress.getLocalHost().getHostName();
		}
		catch (IOException e) {
			return fallback;
		}
	}
}
