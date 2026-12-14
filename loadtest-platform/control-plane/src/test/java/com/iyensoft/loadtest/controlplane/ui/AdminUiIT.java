package com.iyensoft.loadtest.controlplane.ui;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.nio.file.Path;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import com.iyensoft.loadtest.controlplane.domain.EnvironmentKind;
import com.iyensoft.loadtest.controlplane.service.ApplicationService;
import com.iyensoft.loadtest.controlplane.service.EnvironmentInput;
import com.iyensoft.loadtest.controlplane.service.ScenarioInput;
import com.iyensoft.loadtest.controlplane.service.ScenarioService;
import com.iyensoft.loadtest.controlplane.service.ScenarioVersionInput;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;

import tools.jackson.databind.json.JsonMapper;

/**
 * Drives the admin UI in a real browser: sign in, register an application, create a run and abort it. Opt in with
 * {@code -DskipUiTests=false}; the browser channel defaults to msedge ({@code -Dloadtest.browserChannel=}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"loadtest.security.admin-username=admin", "loadtest.security.admin-password=admin-test-password",
		"loadtest.security.worker-username=worker", "loadtest.security.worker-password=worker-test-password" })
@ActiveProfiles("embedded-pg")
class AdminUiIT {

	static Playwright playwright;
	static Browser browser;

	@LocalServerPort
	int port;

	@Autowired
	ApplicationService applications;

	@Autowired
	ScenarioService scenarios;

	@BeforeAll
	static void launch() {
		playwright = Playwright.create();
		String channel = System.getProperty("loadtest.browserChannel", "msedge");
		browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true)
				.setChannel(channel.isBlank() ? null : channel));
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

	@Test
	void adminCanManageApplicationsAndRuns() {
		// A scenario needs a version (JSON authored or converted); seed it directly.
		applications.create(new com.iyensoft.loadtest.controlplane.service.ApplicationInput("seeded", "Seeded app",
				null, null, null, null));
		applications.createEnvironment("seeded", new EnvironmentInput("test", "Test", EnvironmentKind.TEST,
				"http://seeded:8080", null, null, false));
		scenarios.create("seeded", new ScenarioInput("browse", "Browse", null, false));
		scenarios.addVersion("seeded", "browse", new ScenarioVersionInput(JsonMapper.builder().build()
				.readTree("{\"engine\":\"k6\",\"script\":{\"ref\":\"seeded/browse.js\"}}"), null, null, null, null));

		try (var context = browser.newContext()) {
			Page page = context.newPage();
			try {
				drive(page);
			} catch (AssertionError | RuntimeException e) {
				page.screenshot(new Page.ScreenshotOptions().setPath(Path.of("target", "admin-ui-failure.png"))
						.setFullPage(true));
				throw e;
			}
		}
	}

	private void drive(Page page) {
		{
			page.navigate("http://localhost:" + port + "/");

			page.getByLabel("Username", new Page.GetByLabelOptions().setExact(true)).fill("admin");
			page.getByLabel("Password", new Page.GetByLabelOptions().setExact(true)).fill("admin-test-password");
			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Log in")).click();
			assertThat(heading(page, "Test runs")).isVisible();

			// Register an application through the dialog.
			page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Applications")).click();
			assertThat(heading(page, "Applications under test")).isVisible();
			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Register application")).click();
			Locator dialog = page.getByRole(AriaRole.DIALOG);
			dialog.getByLabel("Key").fill("ui-app");
			dialog.getByLabel("Name").fill("UI registered app");
			dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save")).click();
			assertThat(cell(page, "UI registered app")).hasCount(1);

			// Built-in profiles are listed with their derived shape.
			page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Test profiles")).click();
			assertThat(cell(page, "stress-1000")).hasCount(1);
			assertThat(cell(page, "1000")).hasCount(1);

			// Create a run for the seeded application and abort it from its detail page.
			page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Test runs")).click();
			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("New run")).click();
			dialog = page.getByRole(AriaRole.DIALOG);
			pick(page, dialog.getByLabel("Application"), "seeded - Seeded app");
			pick(page, dialog.getByLabel("Environment"), "test (test)");
			pick(page, dialog.getByLabel("Profile"), "smoke - Smoke: 2 VUs for 1 minute");
			Locator scenarioBox = dialog.getByLabel("Scenarios (latest version, weight 1)");
			pick(page, scenarioBox, "browse v1");
			// The multi-select overlay stays open after a pick and blocks pointer events; Tab closes it.
			scenarioBox.press("Tab");
			dialog.getByLabel("Label").fill("from the browser");
			dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save")).click();
			assertThat(page.getByText(Pattern.compile("Run #\\d+ created"))).isVisible();

			cell(page, "from the browser").click();
			assertThat(heading(page, Pattern.compile("Run #\\d+ - from the browser"))).isVisible();
			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Abort")).click();
			assertThat(page.getByText("aborted", new Page.GetByTextOptions().setExact(true))).isVisible();

			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sign out")).click();
			assertThat(page.getByLabel("Username", new Page.GetByLabelOptions().setExact(true))).isVisible();
		}
	}

	private static Locator heading(Page page, String name) {
		return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(name));
	}

	private static Locator heading(Page page, Pattern name) {
		return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(name));
	}

	private static Locator cell(Page page, String text) {
		// Playwright evaluates the regex in JavaScript, which has no \Q...\E quoting.
		String escaped = text.replaceAll("[\\\\^$.|?*+()\\[\\]{}]", "\\\\$0");
		return page.locator("vaadin-grid-cell-content")
				.filter(new Locator.FilterOptions().setHasText(Pattern.compile("^" + escaped + "$")));
	}

	private static void pick(Page page, Locator comboBox, String option) {
		comboBox.click();
		page.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName(option).setExact(true)).click();
	}
}
