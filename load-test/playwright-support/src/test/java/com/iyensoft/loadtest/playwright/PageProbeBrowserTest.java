package com.iyensoft.loadtest.playwright;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Runs the probe and session in a real browser against a tiny local server. Enabled with
 * {@code -Dloadtest.browserChannel=msedge} (or {@code chromium} when Playwright's browsers are installed).
 */
@EnabledIfSystemProperty(named = LoadTestRecording.BROWSER_CHANNEL_PROPERTY, matches = ".+")
class PageProbeBrowserTest {

	static final String PAGE = """
			<!doctype html><html><head><title>probe</title></head><body>
			<h1>Hello probe</h1><p>Some text that paints.</p>
			<script>
			  window.Vaadin = { Flow: { clients: { app: { busy: true, isActive() { return this.busy; } } } } };
			  setTimeout(() => { window.Vaadin.Flow.clients.app.busy = false; }, 300);
			  fetch('/app?v-r=uidl&v-uiId=0', { method: 'POST', body: '{}' });
			  fetch('/boom');
			  console.error('something broke');
			</script></body></html>""";

	static HttpServer server;
	static String base;

	@BeforeAll
	static void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", PageProbeBrowserTest::handle);
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterAll
	static void stop() {
		server.stop(0);
	}

	static void handle(HttpExchange exchange) throws IOException {
		String path = exchange.getRequestURI().getPath();
		int status = path.equals("/boom") ? 503 : 200;
		String body = switch (path) {
			case "/app" -> "{}";
			case "/boom" -> "unavailable";
			case "/error" -> "<div class='v-system-error'>Session expired</div>";
			default -> PAGE;
		};
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", path.equals("/app") ? "application/json" : "text/html");
		exchange.sendResponseHeaders(status, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}

	@Test
	void collectsBrowserMetricsAndWaitsForVaadin() {
		try (Playwright playwright = Playwright.create(); Browser browser = LoadTestRecording.launchBrowser(playwright)) {
			BrowserContext context = browser.newContext();
			PageProbe probe = PageProbe.attach(context);
			Page page = context.newPage();
			ScenarioSession session = ScenarioSession.builder(page).baseUrl(base).build();

			page.navigate(base + "/");
			session.waitForVaadin();
			assertEquals(Boolean.FALSE, page.evaluate("() => window.Vaadin.Flow.clients.app.isActive()"));
			page.waitForLoadState();
			page.waitForTimeout(500);
			probe.sampleHeap(page);

			page.navigate(base + "/error");
			IllegalStateException error = assertThrows(IllegalStateException.class, session::waitForVaadin);
			assertTrue(error.getMessage().contains("Session expired"), error.getMessage());
			page.waitForTimeout(300);
			context.close();

			PageProbe.Snapshot s = probe.snapshot();
			assertEquals(2, s.ttfb().size(), "one navigation timing per document: " + s);
			assertEquals(2, s.load().size(), s.toString());
			assertFalse(s.fcp().isEmpty(), s.toString());
			assertFalse(s.lcp().isEmpty(), s.toString());
			assertEquals(1, s.vaadinRoundTrips().size(), s.toString());
			assertTrue(s.jsHeapUsed().isPresent(), s.toString());
			// Chromium also logs the 503 as a console error
			assertTrue(s.consoleErrors() >= 1, s.toString());
			assertTrue(s.errorSamples().contains("console: something broke"), s.errorSamples().toString());
			assertEquals(1, s.failedRequests(), s.toString());
			assertTrue(s.errorSamples().contains("request: GET " + base + "/boom -> 503"), s.errorSamples().toString());
		}
	}
}
