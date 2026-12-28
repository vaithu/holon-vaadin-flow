import { expect, test } from '@playwright/test';

test.use({ viewport: { width: 1440, height: 900 } });

test('manager bulk-approves submitted timesheets', async ({ page }) => {
  await page.goto('/timesheets', { waitUntil: 'domcontentloaded' });
  await expect(page.getByText('TS-2026-1007').first()).toBeVisible({ timeout: 60_000 });
  await page.getByRole('button', { name: 'Submitted', exact: true }).click();
  await page.waitForTimeout(800);
  const boxes = page.getByRole('checkbox', { name: /Select Row/i });
  await expect(boxes.first()).toBeVisible({ timeout: 15_000 });
  await boxes.first().check();
  await page.screenshot({ path: 'target/timesheet-shots/desktop-4-bulk.png' });
  await page.getByRole('button', { name: 'Approve', exact: true }).first().click();
  await page.waitForTimeout(1000);
  await page.getByRole('button', { name: 'Approved', exact: true }).click();
  await page.waitForTimeout(800);
  await expect(page.getByText('TS-2026-1007').first()).toBeVisible();
});
