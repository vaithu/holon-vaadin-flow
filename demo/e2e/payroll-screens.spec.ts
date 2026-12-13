import { expect, test } from '@playwright/test';

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const OUT = 'target/timesheet-shots';

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}

test.describe('payroll phone', () => {
  test.use({ viewport: { width: 320, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2, userAgent: IOS_UA });

  test('list and detail', async ({ page }) => {
    await page.goto('/payroll', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: 60_000 });
    await noOverflow(page);
    await page.screenshot({ path: `${OUT}/payroll-phone-1-list.png` });
    await page.locator('.entity-list .mli').first().click();
    await expect(page.getByText('Elena Lindqvist').first()).toBeVisible({ timeout: 30_000 });
    await noOverflow(page);
    await page.screenshot({ path: `${OUT}/payroll-phone-2-detail.png` });
  });
});

test.describe('payroll desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('list, detail, mark paid', async ({ page }) => {
    await page.goto('/payroll', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('PR-2026-0002').first()).toBeVisible({ timeout: 60_000 });
    await page.goto('/payroll-detail', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('2,280').first()).toBeVisible({ timeout: 30_000 });
    await page.screenshot({ path: `${OUT}/payroll-desktop-1-detail.png` });
    await page.getByRole('button', { name: 'Mark paid' }).first().click();
    await expect(page.getByText('Paid').first()).toBeVisible({ timeout: 15_000 });
  });
});
