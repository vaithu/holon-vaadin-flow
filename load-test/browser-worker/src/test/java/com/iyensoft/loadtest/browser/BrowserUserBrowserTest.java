package com.iyensoft.loadtest.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.iyensoft.loadtest.playwright.BrowserScenario;
import com.iyensoft.loadtest.playwright.DataPartition;
import com.iyensoft.loadtest.playwright.DataSet;
import com.iyensoft.loadtest.playwright.ScenarioSession;
import com.iyensoft.loadtest.worker.core.WorkerSettings;
import com.sun.net.httpserver.HttpServer;

/**
 * Runs two browser users against a local page with a real browser. Enabled with
 * {@code -Dloadtest.browserChannel=msedge} (or chrome, or chromium for Playwright's bundled browser).
 */
@EnabledIfSystemProperty(named = "loadtest.browserChannel", matches = ".+")
class BrowserUserBrowserTest {

	@Test
	void usersIterateWithFreshContextsAndReportMetrics() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			byte[] body = """
					<html><body><h1 id="t">Hello</h1><script>
					document.getElementById('t').textContent = 'Hello ' + (document.cookie ? 'again' : 'new');
					document.cookie = 'seen=1';</script></body></html>""".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "text/html");
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
		try {
			String channel = System.getProperty("loadtest.browserChannel");
			WorkerSettings settings = new WorkerSettings(URI.create("http://unused"), "w", "p", "b1", "h", 2,
					Path.of("target/work"), Path.of("target/secrets"), Duration.ofSeconds(10), Duration.ofSeconds(1),
					Duration.ofSeconds(1));
			BrowserWorkerConfig config = new BrowserWorkerConfig(settings,
					"chromium".equals(channel) ? null : channel, true, 15_000, 60);
			BrowserEngine engine = new BrowserEngine(config, null, null, null, "test");

			BrowserScenario scenario = session -> {
				String user = session.row("users").get("username");
				session.step("Open", () -> {
					session.page().navigate(session.baseUrl() + "/?u=" + user);
				});
				String text = session.step("Read", () -> session.page().locator("#t").textContent());
				if (!text.equals("Hello new")) {
					throw new IllegalStateException("context was reused: " + text + " pw=" + session.secret("PW"));
				}
				if (session.iteration() == 3) {
					throw new IllegalStateException("planned failure with secret " + session.secret("PW"));
				}
			};
			BrowserPlan.ScenarioPlan sp = new BrowserPlan.ScenarioPlan("s", "v", 1, "s.jar", "x.S", Map.of(),
					List.of(), List.of(), 0);
			BrowserPlan plan = new BrowserPlan("http://127.0.0.1:" + server.getAddress().getPort(), 2, 0, 0, 1, 45, 0,
					List.of(sp));
			BrowserEngine.Loaded loaded = new BrowserEngine.Loaded(sp, scenario,
					Map.of("users", new ScenarioSession.Data(DataSet.parse("username\nu1\nu2\n"), DataPartition.PER_VU)),
					Map.of("PW", "pa55word"));
			Metrics metrics = new Metrics("worker:b1");
			BrowserEngine.RunState state = new BrowserEngine.RunState(2, Set.of("pa55word"));
			Instant deadline = Instant.now().plusSeconds(45);
			for (int i = 0; i < 2; i++) {
				int local = i;
				Thread t = new Thread(() -> engine.user(local, plan, Map.of("s", loaded), metrics, state, deadline));
				t.setDaemon(true);
				t.start();
			}
			assertTrue(state.done.await(180, TimeUnit.SECONDS), "browser users finished");

			assertEquals(null, state.fatal.get(), String.valueOf(state.fatal.get()));
			long iterations = state.iterations.get();
			assertTrue(iterations >= 4, "iterations: " + iterations);
			assertEquals(iterations, (long) metrics.stat(Metrics.ITERATIONS, "worker:b1", "count").getAsDouble());
			double ok = metrics.stat(Metrics.WORKFLOW_OK, "worker:b1", "rate").getAsDouble();
			assertEquals((iterations - 1d) / iterations, ok, 1e-9, "only iteration 3 fails");
			assertEquals(List.of("s: planned failure with secret ***"), state.errorSamples());
			assertTrue(metrics.stat(Metrics.TTFB, "worker:b1", "count").getAsDouble() >= iterations - 1);
			assertTrue(metrics.stat(Metrics.STEP_DURATION, "worker:b1/step:Open", "p95").isPresent());
		}
		finally {
			server.stop(0);
		}
	}
}
