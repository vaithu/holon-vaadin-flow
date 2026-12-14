package com.iyensoft.loadtest.browser;

import java.util.Map;

import com.iyensoft.loadtest.worker.core.WorkerSettings;

/**
 * Browser worker configuration: the shared {@link WorkerSettings} plus
 *
 * <pre>
 * WORKER_MAX_VUS             concurrent browsers this worker runs (default 10; budget about 1 CPU and 500 MB each)
 * WORKER_BROWSER_CHANNEL     browser to launch: empty for Playwright's bundled Chromium, or chrome, msedge, ...
 * WORKER_HEADLESS            false to show the browsers (debugging only; default true)
 * WORKER_ACTION_TIMEOUT_SECONDS  default timeout of a Playwright action or navigation (default 30)
 * WORKER_MAX_RAMP_SECONDS    longest time over which this worker staggers its browser starts (default 60)
 * </pre>
 */
public record BrowserWorkerConfig(WorkerSettings settings, String browserChannel, boolean headless,
		double actionTimeoutMs, long maxRampSeconds) {

	public static final int DEFAULT_MAX_VUS = 10;

	public static BrowserWorkerConfig fromEnvironment(Map<String, String> env) {
		return new BrowserWorkerConfig(WorkerSettings.fromEnvironment(env, DEFAULT_MAX_VUS, "browser-worker"),
				WorkerSettings.blankToNull(env.get("WORKER_BROWSER_CHANNEL")),
				!"false".equalsIgnoreCase(env.getOrDefault("WORKER_HEADLESS", "true")),
				Long.parseLong(env.getOrDefault("WORKER_ACTION_TIMEOUT_SECONDS", "30")) * 1000d,
				Long.parseLong(env.getOrDefault("WORKER_MAX_RAMP_SECONDS", "60")));
	}

	public String name() {
		return settings.name();
	}
}
