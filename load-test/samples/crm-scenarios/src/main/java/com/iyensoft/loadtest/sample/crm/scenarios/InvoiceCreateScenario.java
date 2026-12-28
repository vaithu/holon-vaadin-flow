package com.iyensoft.loadtest.sample.crm.scenarios;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.Map;

import com.iyensoft.loadtest.playwright.BrowserScenario;
import com.iyensoft.loadtest.playwright.BrowserSession;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * "Create invoice", a multi-step workflow: authenticate, navigate to invoices, start a new invoice, pick a customer
 * and a product with lazy-loading combo boxes, add the line, create the invoice (which decrements stock), log out.
 * <p>
 * Data sets (optional): {@code users} ({@code username}) and {@code invoices} ({@code customer}, {@code product},
 * {@code quantity}), both of the same tenant. Defaults: {@value #DEFAULT_QUANTITY} x {@value #DEFAULT_PRODUCT} for
 * {@value #DEFAULT_CUSTOMER} as {@value CrmSteps#DEFAULT_USER}. Secret: {@code CRM_TEST_PASSWORD}.
 * </p>
 */
public class InvoiceCreateScenario implements BrowserScenario {

	/** Both of tenant acme, like {@value CrmSteps#DEFAULT_USER}; the customer is Active. */
	public static final String DEFAULT_CUSTOMER = "Customer 00045";
	public static final String DEFAULT_PRODUCT = "Product 0045";
	public static final String DEFAULT_QUANTITY = "3";

	@Override
	public void run(BrowserSession session) {
		Page page = session.page();
		Map<String, String> data = CrmSteps.row(session, "invoices", Map.of("customer", DEFAULT_CUSTOMER,
				"product", DEFAULT_PRODUCT, "quantity", DEFAULT_QUANTITY));
		String customer = data.get("customer");
		String product = data.get("product");
		String quantity = data.get("quantity");

		CrmSteps.authenticate(session, "/", "Customers");

		session.step("Open invoices", () -> {
			page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Invoices")).click();
			assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Invoices")))
					.isVisible();
		});

		Locator dialog = page.getByRole(AriaRole.DIALOG);
		session.step("Start invoice", () -> {
			page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("New invoice")).click();
			assertThat(dialog.getByLabel("Customer")).isVisible();
		});

		session.step("Choose customer", () -> pick(page, dialog.getByLabel("Customer"), customer));

		Locator lineCell = dialog.locator("vaadin-grid-cell-content")
				.filter(new Locator.FilterOptions().setHasText(product));
		session.step("Add line", () -> {
			pick(page, dialog.getByLabel("Product"), product);
			Locator qty = dialog.getByLabel("Quantity", new Locator.GetByLabelOptions().setExact(true));
			qty.fill(quantity);
			qty.press("Tab");
			dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Add line")).click();
			assertThat(lineCell).hasCount(1);
		});

		session.step("Create invoice", () -> {
			dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Create invoice")).click();
			assertThat(page.getByText("Invoice created")).isVisible();
			session.waitForVaadin();
		});

		CrmSteps.logout(session);
	}

	/** Types into a combo box and selects the single matching suggestion. */
	private static void pick(Page page, Locator comboInput, String text) {
		comboInput.fill(text);
		Locator option = page.getByRole(AriaRole.OPTION, new Page.GetByRoleOptions().setName(text).setExact(true));
		option.click();
		assertThat(comboInput).hasValue(text);
	}
}