import { expect, test } from '@playwright/test';

test.use({ viewport: { width: 1400, height: 900 } });

test('/quotations/:id loads with the master scrolled to the opened row', async ({ page }) => {
  await page.goto('/quotations/40', { waitUntil: 'domcontentloaded' });
  const grid = page.locator('vaadin-grid').first();
  await expect(grid).toBeVisible({ timeout: 30_000 });
  await expect.poll(() => grid.evaluate((g: any) => g._firstVisibleIndex), { timeout: 15_000 }).toBeGreaterThan(0);
  await expect(page).toHaveURL(/\/quotations\/40$/);
});
