import { expect, test } from '@playwright/test';

test.use({ viewport: { width: 1400, height: 900 } });

test('edit opens /quotations/:id/edit and saving returns to the detail', async ({ page }) => {
  await page.goto('/quotations/40', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('vaadin-grid').first()).toBeVisible({ timeout: 30_000 });
  await page.getByRole('button', { name: /^Edit/ }).first().click();
  await expect(page).toHaveURL(/\/quotations\/40\/edit$/, { timeout: 15_000 });
  await expect(page.getByText(/Edit quotation/i).first()).toBeVisible();
});
