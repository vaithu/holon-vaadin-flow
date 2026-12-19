import { expect, test } from '@playwright/test';

// A record far from page 1, opened as after a save: returning to the list opens the page that holds it and the
// marked row is in view.
test('the list opens on the page of the opened record', async ({ page }) => {
  await page.goto('/crm-customers/9000', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { level: 3 }).nth(1)).toBeVisible({ timeout: 60_000 });
  await page.waitForTimeout(3000);
  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  const marked = page.locator('.entity-last-opened').first();
  await expect(marked).toBeVisible({ timeout: 30_000 });
  await expect(marked).toBeInViewport();
});

