import { expect, test } from '@playwright/test';

/**
 * A panel with a trailing header button (EntityDetailBuilder.panel(title, content, header)) on the product detail,
 * on iOS, Android and desktop. Screenshots go to target/panel-header-shots.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const OUT = 'target/panel-header-shots';

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  for (const width of [320, 390]) {
    test.describe(`panel header ${platform.name} ${width}`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        deviceScaleFactor: 2,
        userAgent: platform.userAgent,
      });

      test('product detail: pricing panel with a header button', async ({ page }) => {
        await page.goto('/products', { waitUntil: 'domcontentloaded' });
        await expect(page.locator('.entity-list__row').first()).toBeVisible({ timeout: 60_000 });
        await page.locator('.entity-list__row').first().click();
        const button = page.getByRole('button', { name: 'Edit price' });
        await expect(button).toBeVisible({ timeout: 30_000 });
        await button.scrollIntoViewIfNeeded();
        await page.waitForTimeout(600);
        await noOverflow(page);
        await page.screenshot({ path: `${OUT}/${platform.name}-${width}.png` });
      });
    });
  }
}

test.describe('panel header desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('product detail: pricing panel with a header button', async ({ page }) => {
    await page.goto('/product-detail', { waitUntil: 'domcontentloaded' });
    const button = page.getByRole('button', { name: 'Edit price' });
    await expect(button).toBeVisible({ timeout: 60_000 });
    await page.waitForTimeout(600);
    await page.screenshot({ path: `${OUT}/desktop.png` });
    await button.click();
    await expect(page.locator('vaadin-notification-card')).toContainText('Edit price of');
  });
});
