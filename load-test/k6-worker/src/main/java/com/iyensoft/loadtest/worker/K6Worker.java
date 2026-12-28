package com.iyensoft.loadtest.worker;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.iyensoft.loadtest.worker.core.ControlPlaneClient;
import com.iyensoft.loadtest.worker.core.SecretResolver;
import com.iyensoft.loadtest.worker.core.WorkerAgent;

import tools.jackson.databind.json.JsonMapper;

/**
 * k6 load generator agent: a {@link WorkerAgent} that runs each assignment with {@link RunExecutor}. Configuration:
 * {@link WorkerConfig}.
 */
public final class K6Worker {

	private static final Logger LOG = System.getLogger(K6Worker.class.getName());

	private K6Worker() {
	}

	public static void main(String[] args) throws InterruptedException {
		Map<String, String> env = System.getenv();
		WorkerConfig config = WorkerConfig.fromEnvironment(env);
		LOG.log(Level.INFO, "starting k6 worker {0}", config);
		JsonMapper json = JsonMapper.builder().build();
		ControlPlaneClient api = new ControlPlaneClient(config.controlPlane(), config.user(), config.password(), json);
		RunExecutor executor = new RunExecutor(config, api, new SecretResolver(env, config.secretsDir()), json, env,
				k6Version(config.k6Binary()));
		new WorkerAgent(config.settings(), api, executor, json).run();
	}

	/** First line of {@code k6 version}, e.g. {@code k6 v2.4.0 (...)} becomes {@code v2.4.0}. */
	static String k6Version(String binary) {
		try {
			Process p = new ProcessBuilder(binary, "version").redirectErrorStream(true).start();
			String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
			p.waitFor(30, TimeUnit.SECONDS);
			String[] words = out.split("\\s+");
			return words.length > 1 ? words[1] : out;
		}
		catch (IOException e) {
			throw new IllegalStateException("k6 is not available as '" + binary + "': " + e.getMessage(), e);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return "unknown";
		}
	}
}