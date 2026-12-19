package com.iyensoft.loadtest.sample.crm.scenarios;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.Map;
import java.util.regex.Pattern;

import com.iyensoft.loadtest.playwright.BrowserSession;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Steps shared by the sample CRM journeys. Test accounts and data rows belong to tenants round-robin (number
 * {@code n} is tenant {@code ((n - 1) % 4) + 1}), so a journey's user and data row must be of the same tenant; data
 * sets therefore carry a {@code tenant} column and the defaults are all tenant {@code acme}.
 */
final class CrmSteps {

	static final String DEFAULT_USER = "user0001";

	private CrmSteps() {
	}

	static String username(BrowserSession session) {
		if (session.hasData("users")) {
			return session.row("users").get("username");
		}
		String user = System.getenv("CRM_TEST_USER");
		return user == null || user.isBlank() ? DEFAULT_USER : user;
	}

	static Map<String, String> row(BrowserSession session, String dataSet, Map<String, String> defaults) {
		return session.hasData(dataSet) ? session.row(dataSet) : defaults;
	}

	/** Opens {@code path}, signs in on the login page it redirects to and waits for {@code heading}. */
	static void authenticate(BrowserSession session, String path, String heading) {
		Page page = session.page();
		String username = username(session);
		session.step("Authenticate", () -> {
			page.navigate(session.baseUrl() + path);
			page.getByLabel("Username", new Page.GetByLabelOptions().setExact(true)).fill(username);
			page.getByLabel("Password", new Page.GetByLabelOptions().setExact(true))
					.fill(session.secret("CRM_TEST_PASSWORD"));
			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Log in")).click();
			assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(heading))).isVisible();
		});
	}

	static void logout(BrowserSession session) {
		Page page = session.page();
		session.step("Log out", () -> {
			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Log out")).click();
			assertThat(page.getByLabel("Username")).isVisible();
		});
	}

	/**
	 * Visible grid cells containing {@code text}. vaadin-grid recycles row elements, so a row that scrolled or was
	 * filtered away can keep its stale (hidden) cell content in the DOM.
	 */
	static Locator gridCells(Locator scope, String text) {
		return scope.locator("vaadin-grid-cell-content")
				.filter(new Locator.FilterOptions().setHasText(text).setVisible(true));
	}

	static Locator gridCells(Locator scope, Pattern text) {
		return scope.locator("vaadin-grid-cell-content")
				.filter(new Locator.FilterOptions().setHasText(text).setVisible(true));
	}

	/** Playwright evaluates the pattern as a JavaScript regex, which has no \Q...\E quoting. */
	static String escapeRegex(String text) {
		return text.replaceAll("[\\\\^$.|?*+()\\[\\]{}/-]", "\\\\$0");
	}
}
