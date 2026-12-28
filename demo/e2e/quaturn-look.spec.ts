import { expect, test } from '@playwright/test';

test.use({ viewport: { width: 1500, height: 900 } });

for (const route of ['quotations', 'sales-orders', 'customers']) {
  test(`quaturn look ${route}`, async ({ page }) => {
    await page.goto('/' + route, { waitUntil: 'domcontentloaded' });
    await page.waitForSelector("vaadin-side-nav, .entity-list", { timeout: 90000 }).catch(() => {}); await page.waitForTimeout(1500);
    await page.screenshot({ path: `target/quaturn-shots/${route}.png` });
  });
}
test('brand loaded', async ({ page }) => {
  await page.goto('/quotations', { waitUntil: 'domcontentloaded' });
  await page.waitForTimeout(3000);
  const v = await page.evaluate(() => getComputedStyle(document.documentElement).getPropertyValue('--brand-600').trim());
  expect(v).toBe('#0f766e');
});
