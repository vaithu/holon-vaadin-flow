package com.iyensoft.loadtest.sample.crm;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.playwright.LoadTestRecording;
import com.iyensoft.loadtest.playwright.ScenarioSession;
import com.iyensoft.loadtest.sample.crm.scenarios.InventoryAdjustScenario;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

/**
 * Runs {@link InventoryAdjustScenario} once as a normal Playwright E2E test. When {@code loadtest.harDir} is set it
 * records the HAR that is converted into a k6 script; the same class is uploaded as a jar for browser load.
 * <p>
 * Requires a running application and the {@code CRM_TEST_PASSWORD} environment variable.
 */
class InventoryAdjustScenarioIT {

	static Playwright playwright;
	static Browser browser;
	BrowserContext context;
	Page page;

	@BeforeAll
	static void launch() {
		playwright = Playwright.create();
		browser = LoadTestRecording.launchBrowser(playwright);
	}

	@AfterAll
	static void shutdown() {
		if (browser != null) {
			browser.close();
		}
		if (playwright != null) {
			playwright.close();
		}
	}

	@BeforeEach
	void open() {
		context = LoadTestRecording.createBrowserContext(browser, "inventory-adjust");
		page = context.newPage();
	}

	@AfterEach
	void close() {
		// Closing the context flushes the HAR file.
		context.close();
	}

	@Test
	void adjustProductStock() throws Exception {
		new InventoryAdjustScenario().run(ScenarioSession.local(page).build());
	}
}