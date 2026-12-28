import { expect, test } from '@playwright/test';

// A record opened straight on its detail (as after saving a form) is the one the list marks when the user returns,
// not the row that was clicked earlier.
test('the list marks the customer whose detail was opened last', async ({ page }) => {
  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  const rows = page.locator('vaadin-grid-cell-content', { hasText: /C-SEED/ });
  await expect(rows.first()).toBeVisible({ timeout: 30_000 });

  await rows.nth(1).click();
  await expect(page).toHaveURL(/\/crm-customers\/\d+/);
  const target = page.url();
  const name = (await rows.nth(1).innerText().catch(() => '')).split('\n')[0].trim();

  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  await expect(rows.first()).toBeVisible({ timeout: 30_000 });
  await rows.first().click();
  await expect(page).toHaveURL(/\/crm-customers\/\d+/);
  expect(page.url()).not.toBe(target);

  await page.goto(target, { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { level: 3 }).nth(1)).toBeVisible({ timeout: 30_000 });
  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('row', { name: new RegExp(name) }).locator('.entity-last-opened').first()).toBeVisible({ timeout: 30_000 });
  expect(name.length).toBeGreaterThan(0);
});
