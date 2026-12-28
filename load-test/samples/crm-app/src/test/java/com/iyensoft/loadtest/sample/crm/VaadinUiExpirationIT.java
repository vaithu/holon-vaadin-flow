package com.iyensoft.loadtest.sample.crm;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.playwright.LoadTestRecording;
import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Verifies that browser heartbeats keep an idle UI alive, while close-idle-sessions still enforces the HTTP session
 * timeout. Run against the {@code expiration-test} Spring profile.
 */
class VaadinUiExpirationIT {

	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final String BASE_URL = System.getProperty("loadtest.baseUrl", "http://localhost:18080");
	private static final String MANAGEMENT_URL = System.getProperty("loadtest.managementUrl",
			"http://localhost:18082");

	static Playwright playwright;
	static Browser browser;
	static APIRequestContext managementRequest;
	BrowserContext context;
	Page page;

	@BeforeAll
	static void launch() {
		playwright = Playwright.create();
		browser = LoadTestRecording.launchBrowser(playwright);
		managementRequest = playwright.request().newContext();
	}

	@AfterAll
	static void shutdown() {
		if (browser != null) {
			browser.close();
		}
		if (managementRequest != null) {
			managementRequest.dispose();
		}
		if (playwright != null) {
			playwright.close();
		}
	}

	@BeforeEach
	void open() {
		context = LoadTestRecording.createBrowserContext(browser, "ui-expiration");
		page = context.newPage();
	}

	@AfterEach
	void close() {
		context.close();
	}

	@Test
	void heartbeatKeepsUiAliveButIdleSessionExpires() throws Exception {
		String password = System.getenv("CRM_TEST_PASSWORD");
		if (password == null || password.isBlank()) {
			throw new IllegalStateException("CRM_TEST_PASSWORD must be set");
		}
		String username = System.getenv().getOrDefault("CRM_TEST_USER", "user0001");

		page.navigate(BASE_URL + "/");
		page.getByLabel("Username", new Page.GetByLabelOptions().setExact(true)).fill(username);
		page.getByLabel("Password", new Page.GetByLabelOptions().setExact(true)).fill(password);
		page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Log in")).click();
		assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Customers"))).isVisible();

		page.waitForTimeout(7_000);
		assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Customers"))).isVisible();

		APIResponse evidenceResponse = managementRequest.get(MANAGEMENT_URL + "/actuator/loadtestevidence");
		if (!evidenceResponse.ok()) {
			throw new AssertionError("Load-test evidence endpoint returned HTTP " + evidenceResponse.status());
		}
		JsonNode evidence = JSON.readTree(evidenceResponse.body());
		long heartbeatCount = evidence.at("/vaadin/requests/heartbeat").asLong(-1);
		if (heartbeatCount < 3) {
			throw new AssertionError("Expected at least three browser heartbeats, got " + heartbeatCount);
		}
		long sessionsDestroyedBefore = evidence.at("/vaadin/sessionsDestroyed").asLong(-1);
		if (sessionsDestroyedBefore < 0) {
			throw new AssertionError("Vaadin session-destruction evidence was unavailable");
		}
		long uidlRequestsBefore = evidence.at("/vaadin/requests/uidl").asLong(-1);

		page.waitForTimeout(16_000);
		long sessionsDestroyedAfter = sessionsDestroyedBefore;
		long uidlRequestsAfter = uidlRequestsBefore;
		for (int attempt = 0; attempt < 45 && sessionsDestroyedAfter <= sessionsDestroyedBefore; attempt++) {
			Thread.sleep(1_000);
			APIResponse expiredEvidenceResponse = managementRequest.get(MANAGEMENT_URL + "/actuator/loadtestevidence");
			if (!expiredEvidenceResponse.ok()) {
				throw new AssertionError(
						"Load-test evidence endpoint returned HTTP " + expiredEvidenceResponse.status());
			}
			JsonNode expiredEvidence = JSON.readTree(expiredEvidenceResponse.body());
			sessionsDestroyedAfter = expiredEvidence.at("/vaadin/sessionsDestroyed").asLong(-1);
			uidlRequestsAfter = expiredEvidence.at("/vaadin/requests/uidl").asLong(-1);
		}
		if (sessionsDestroyedAfter <= sessionsDestroyedBefore) {
			throw new AssertionError("Expected the idle Vaadin session to be destroyed; destroyed-session count "
					+ "remained at " + sessionsDestroyedAfter + " (UIDL requests: " + uidlRequestsBefore + " -> "
					+ uidlRequestsAfter + ")");
		}
	}
}
