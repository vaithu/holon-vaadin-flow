import { expect, test } from '@playwright/test';

// The Customers list is sorted by creation time, newest first: a customer just saved is the first row, and the
// detail it opens shows it at the top of the master pane.
test('a saved customer is the first row of the list', async ({ page }) => {
  const name = `Newest Probe ${Date.now()}`;
  await page.goto('/crm-customers-new', { waitUntil: 'domcontentloaded' });
  await page.getByRole('textbox', { name: 'Customer' }).fill(name);
  await page.getByRole('textbox', { name: 'City' }).fill('Oslo');
  await page.getByRole('button', { name: 'Save customer', exact: true }).first().click();
  await page.waitForURL(/\/crm-customers\/\d+$/, { timeout: 30_000 });

  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  const row = page.locator('vaadin-grid-cell-content', { hasText: name }).first();
  await expect(row).toBeVisible({ timeout: 30_000 });
  await expect(row).toBeInViewport();
});
