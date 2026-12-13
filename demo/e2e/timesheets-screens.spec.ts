import { expect, test } from '@playwright/test';

/** Timesheets (list, detail with the hours grid, new form hours step) on phone and desktop. Shots go to target/timesheet-shots. */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const OUT = 'target/timesheet-shots';

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}

async function toHoursStep(page) {
  await page.goto('/timesheets-new', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('.ecf')).toBeVisible({ timeout: 30_000 });
  await page.waitForTimeout(600);
  await expect(page.locator('.wg-add:visible').first()).toBeVisible({ timeout: 15_000 });
  await page.waitForTimeout(400);
}

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  for (const width of [320, 390]) {
    test.describe(`timesheets ${platform.name} ${width}`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        deviceScaleFactor: 2,
        userAgent: platform.userAgent,
      });

      test('list, detail, hours step', async ({ page }) => {
        const shot = (n: string) => page.screenshot({ path: `${OUT}/${platform.name}-${width}-${n}.png` });
        await page.goto('/timesheets', { waitUntil: 'domcontentloaded' });
        await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: 60_000 });
        await page.waitForTimeout(600);
        await noOverflow(page);
        await shot('1-list');

        await page.locator('.entity-list .mli').first().click();
        await expect(page.locator('.wg-line:visible').first()).toBeVisible({ timeout: 30_000 });
        await noOverflow(page);
        await shot('2-detail');

        await toHoursStep(page);
        await noOverflow(page);
        await expect(page.locator('.wg-days')).toBeVisible();
        await shot('3-hours');
      });
    });
  }
}

test.describe('timesheets desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('list, detail, hours step', async ({ page }) => {
    const shot = (n: string) => page.screenshot({ path: `${OUT}/desktop-${n}.png` });
    await page.goto('/timesheets', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('TS-2026-1008').first()).toBeVisible({ timeout: 60_000 });
    await page.waitForTimeout(600);
    await shot('1-list');
    await page.goto('/timesheet-detail', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.wg-line:visible').first()).toBeVisible({ timeout: 30_000 });
    await page.waitForTimeout(600);
    await shot('2-detail');
    await toHoursStep(page);
    await expect(page.locator('.wg-head')).toBeVisible();
    await shot('3-hours');
  });
});
