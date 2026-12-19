package com.iyensoft.loadtest.sample.crm.scenarios;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.Map;
import java.util.regex.Pattern;

import com.iyensoft.loadtest.playwright.BrowserScenario;
import com.iyensoft.loadtest.playwright.BrowserSession;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * "Customer edit": authenticate, search, filter, open a record, change its credit limit, save, verify, log out.
 * <p>
 * Data sets (optional): {@code users} with a {@code username} column and {@code customers} with {@code search} and
 * {@code creditLimit} columns, both of the same tenant. Without them it edits {@value #DEFAULT_CUSTOMER} as
 * {@code CRM_TEST_USER} (default {@value CrmSteps#DEFAULT_USER}), which is what the HAR recording uses. Secret:
 * {@code CRM_TEST_PASSWORD}.
 * </p>
 */
public class CustomerEditScenario implements BrowserScenario {

	public static final String DEFAULT_USER = CrmSteps.DEFAULT_USER;
	/** Active and of tenant acme, like {@value CrmSteps#DEFAULT_USER}. */
	public static final String DEFAULT_CUSTOMER = "Customer 00045";
	public static final String DEFAULT_CREDIT_LIMIT = "12345";

	@Override
	public void run(BrowserSession session) {
		Page page = session.page();
		Map<String, String> customer = CrmSteps.row(session, "customers",
				Map.of("search", DEFAULT_CUSTOMER, "creditLimit", DEFAULT_CREDIT_LIMIT));
		String name = customer.get("search");
		String creditLimit = customer.get("creditLimit");

		CrmSteps.authenticate(session, "/", "Customers");

		Locator row = CrmSteps.gridCells(page.locator("body"), name);
		session.step("Search customer", () -> {
			Locator search = page.getByLabel("Search");
			search.fill(name);
			search.press("Enter");
			// Only the toolbar filter select is attached before the editor dialog opens.
			page.locator("vaadin-select").first().click();
			page.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName("Active").setExact(true)).click();
			assertThat(row).hasCount(1);
		});

		// vaadin-dialog's host element uses display: contents, so assert on its content instead.
		Locator dialog = page.getByRole(AriaRole.DIALOG);
		Locator credit = dialog.getByLabel("Credit limit");
		session.step("Open customer", () -> {
			row.click();
			assertThat(credit).isVisible();
		});

		session.step("Save customer", () -> {
			credit.fill(creditLimit);
			credit.press("Tab");
			dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save")).click();
			assertThat(page.getByText("Customer saved")).isVisible();
			assertThat(CrmSteps.gridCells(page.locator("body"),
					Pattern.compile("^" + CrmSteps.escapeRegex(creditLimit) + "$"))).hasCount(1);
			session.waitForVaadin();
		});

		CrmSteps.logout(session);
	}
}