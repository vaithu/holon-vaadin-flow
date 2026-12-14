package com.iyensoft.loadtest.browser;

import java.io.IOException;
import java.io.InputStream;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Map;
import java.util.Properties;

import com.iyensoft.loadtest.worker.core.ControlPlaneClient;
import com.iyensoft.loadtest.worker.core.SecretResolver;
import com.iyensoft.loadtest.worker.core.WorkerAgent;
import com.microsoft.playwright.Playwright;

import tools.jackson.databind.json.JsonMapper;

/**
 * Browser load generator agent: a {@link WorkerAgent} that runs each assignment's Playwright scenarios with
 * {@link BrowserEngine}. Configuration: {@link BrowserWorkerConfig}.
 */
public final class BrowserWorker {

	private static final Logger LOG = System.getLogger(BrowserWorker.class.getName());

	private BrowserWorker() {
	}

	public static void main(String[] args) throws InterruptedException {
		Map<String, String> env = System.getenv();
		BrowserWorkerConfig config = BrowserWorkerConfig.fromEnvironment(env);
		LOG.log(Level.INFO, "starting browser worker {0} (channel {1}, headless {2})", config.settings(),
				config.browserChannel() == null ? "bundled chromium" : config.browserChannel(), config.headless());
		JsonMapper json = JsonMapper.builder().build();
		ControlPlaneClient api = new ControlPlaneClient(config.settings().controlPlane(), config.settings().user(),
				config.settings().password(), json);
		BrowserEngine engine = new BrowserEngine(config, api,
				new SecretResolver(env, config.settings().secretsDir()), json, playwrightVersion());
		new WorkerAgent(config.settings(), api, engine, json).run();
	}

	/** Version of the Playwright Java client on the class path, e.g. {@code 1.63.0}. */
	static String playwrightVersion() {
		try (InputStream in = Playwright.class
				.getResourceAsStream("/META-INF/maven/com.microsoft.playwright/playwright/pom.properties")) {
			if (in != null) {
				Properties p = new Properties();
				p.load(in);
				return p.getProperty("version", "unknown");
			}
		}
		catch (IOException e) {
			LOG.log(Level.DEBUG, "playwright version: {0}", e.getMessage());
		}
		String v = Playwright.class.getPackage().getImplementationVersion();
		return v == null ? "unknown" : v;
	}
}
