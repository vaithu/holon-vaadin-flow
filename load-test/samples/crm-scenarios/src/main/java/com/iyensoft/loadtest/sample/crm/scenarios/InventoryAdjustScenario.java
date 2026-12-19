package com.iyensoft.loadtest.sample.crm.scenarios;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.Map;

import com.iyensoft.loadtest.playwright.BrowserScenario;
import com.iyensoft.loadtest.playwright.BrowserSession;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * "Inventory adjustment": authenticate, search a product, open it, change its stock, save, verify, log out.
 * <p>
 * Data sets (optional): {@code users} ({@code username}) and {@code products} ({@code product}, {@code quantity}),
 * both of the same tenant. Defaults: {@value #DEFAULT_PRODUCT} changed by {@value #DEFAULT_QUANTITY} as
 * {@value CrmSteps#DEFAULT_USER}. Secret: {@code CRM_TEST_PASSWORD}.
 * </p>
 */
public class InventoryAdjustScenario implements BrowserScenario {

	/** Of tenant acme, like {@value CrmSteps#DEFAULT_USER}. */
	public static final String DEFAULT_PRODUCT = "Product 0045";
	public static final String DEFAULT_QUANTITY = "137";

	@Override
	public void run(BrowserSession session) {
		Page page = session.page();
		Map<String, String> data = CrmSteps.row(session, "products",
				Map.of("product", DEFAULT_PRODUCT, "quantity", DEFAULT_QUANTITY));
		String product = data.get("product");
		String quantity = data.get("quantity");

		CrmSteps.authenticate(session, "/inventory", "Inventory");

		Locator row = CrmSteps.gridCells(page.locator("body"), product);
		session.step("Search product", () -> {
			Locator search = page.getByLabel("Search");
			search.fill(product);
			search.press("Enter");
			session.waitForVaadin();
			assertThat(row).hasCount(1);
		});

		Locator dialog = page.getByRole(AriaRole.DIALOG);
		Locator change = dialog.getByLabel("Quantity change");
		session.step("Open product", () -> {
			row.click();
			assertThat(change).isVisible();
		});

		session.step("Adjust stock", () -> {
			change.fill(quantity);
			change.press("Tab");
			dialog.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Save")).click();
			assertThat(page.getByText("Stock updated")).isVisible();
			session.waitForVaadin();
		});

		CrmSteps.logout(session);
	}
}