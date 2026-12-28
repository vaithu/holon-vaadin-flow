import { expect, test } from '@playwright/test';

/**
 * Drivers list -> detail (category tabs) -> edit sheet, on iOS and Android at 320 and 390 and on desktop.
 * Guarantees: no horizontal scroll, the rows and the four tabs render, the form opens, the KPI cards show on desktop.
 * Screenshots go to target/driver-shots.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const OUT = 'target/driver-shots';

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  for (const width of [320, 390]) {
    test.describe(`drivers ${platform.name} ${width}`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        deviceScaleFactor: 2,
        userAgent: platform.userAgent,
      });

      test('list, detail tabs, edit form', async ({ page }) => {
        const shot = (n: string) => page.screenshot({ path: `${OUT}/${platform.name}-${width}-${n}.png` });
        await page.goto('/drivers', { waitUntil: 'domcontentloaded' });
        await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 60_000 });
        await page.waitForTimeout(600);
        await noOverflow(page);
        await shot('1-list');

        await page.locator('.entity-list .entity-media-card').first().click();
        await expect(page.locator('.entity-detail vaadin-tabs')).toBeVisible({ timeout: 30_000 });
        await noOverflow(page);
        for (const tab of ['Overview', 'Licence', 'Employment', 'Activity']) {
          await page.locator('.entity-detail vaadin-tab', { hasText: tab }).click();
          await page.waitForTimeout(300);
          await noOverflow(page);
          await shot(`2-${tab.toLowerCase()}`);
        }
        await page.locator('.entity-detail vaadin-tab', { hasText: 'Overview' }).click();
        await page.getByRole('button', { name: 'Edit' }).first().click();
        await expect(page.getByText('Who they are')).toBeVisible({ timeout: 15_000 });
        await noOverflow(page);
        await shot('3-edit');
      });
    });
  }
}

test.describe('drivers desktop', () => {
  test.use({ viewport: { width: 1280, height: 800 } });

  test('KPI cards render above the chips', async ({ page }) => {
    await page.goto('/drivers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('registered')).toBeVisible({ timeout: 60_000 });
    for (const label of ['Active', 'On leave', 'Suspended']) {
      await expect(page.getByText(label, { exact: true }).first()).toBeVisible();
    }
    await page.screenshot({ path: `${OUT}/desktop-list.png` });
  });
});
