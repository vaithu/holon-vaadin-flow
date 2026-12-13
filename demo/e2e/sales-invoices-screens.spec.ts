import { expect, test } from '@playwright/test';

/**
 * Sales invoices (list, detail with the read-only line items, new form with a line) on iOS, Android and desktop.
 * Screenshots go to target/sales-invoice-shots; the assertions are layout guarantees (no horizontal scroll) and the
 * read-only contract of the line editor in the detail (lines shown, no edit controls).
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const OUT = 'target/sales-invoice-shots';

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  for (const width of [320, 390]) {
    test.describe(`sales invoices ${platform.name} ${width}`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        deviceScaleFactor: 2,
        userAgent: platform.userAgent,
      });

      test('list, detail, read-only lines, new form', async ({ page }) => {
        const shot = (n: string) => page.screenshot({ path: `${OUT}/${platform.name}-${width}-${n}.png` });
        await page.goto('/sales-invoices', { waitUntil: 'domcontentloaded' });
        await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: 60_000 });
        await page.waitForTimeout(600);
        await noOverflow(page);
        await shot('1-list');

        await page.locator('.entity-list .mli').first().click();
        await expect(page.locator('.entity-detail vaadin-tabs')).toBeVisible({ timeout: 30_000 });
        await page.waitForTimeout(600);
        await noOverflow(page);
        await shot('2-detail');

        await page.locator('.entity-detail vaadin-tab', { hasText: 'Line items' }).click();
        await expect(page.locator('.ile-card:visible').first()).toBeVisible({ timeout: 15_000 });
        await expect(page.getByRole('button', { name: 'Pick items' })).toHaveCount(0);
        await page.waitForTimeout(400);
        await noOverflow(page);
        await shot('3-lines');

        await page.goto('/sales-invoices-new', { waitUntil: 'domcontentloaded' });
        await expect(page.locator('.ecf')).toBeVisible({ timeout: 30_000 });
        await page.waitForTimeout(600);
        await noOverflow(page);
        await shot('4-new');
      });
    });
  }
}

test.describe('sales invoices desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('list, detail, read-only lines, new form', async ({ page }) => {
    const shot = (n: string) => page.screenshot({ path: `${OUT}/desktop-${n}.png` });
    await page.goto('/sales-invoices', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('vaadin-grid').first()).toBeVisible({ timeout: 60_000 });
    await page.waitForTimeout(600);
    await shot('1-list');
    await page.goto('/sales-invoice-detail', { waitUntil: 'domcontentloaded' });
    await expect(page.getByRole('tab', { name: 'Line items' })).toBeVisible({ timeout: 30_000 });
    await page.waitForTimeout(600);
    await shot('2-detail');
    await page.getByRole('tab', { name: 'Line items' }).click();
    await page.waitForTimeout(600);
    await expect(page.getByRole('button', { name: 'Pick items' })).toHaveCount(0);
    await expect(page.locator('.line-editor-read-only vaadin-grid').first()).toBeVisible();
    await shot('3-lines');
    await page.goto('/sales-invoices-new', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.ecf')).toBeVisible({ timeout: 30_000 });
    await page.waitForTimeout(600);
    await expect(page.getByRole('button', { name: 'Pick items' }).first()).toBeVisible();
    await shot('4-new');
  });
});
