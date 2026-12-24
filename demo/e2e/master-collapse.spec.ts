import { expect, test } from '@playwright/test';

const route = '/master-detail-configurator';

test.describe('master pane collapse', () => {
  test('toggle button and programmatic toggle collapse and expand the master', async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto(route, { waitUntil: 'domcontentloaded' });

    const layout = page.locator('.master-detail-container:has(> .mdl-master-toggle)').first();
    const master = layout.locator('.master-view').first();
    const toggle = layout.locator('> .mdl-master-toggle').first();

    await expect(master).toBeVisible({ timeout: 30_000 });
    await expect(toggle).toBeVisible();
    await expect(layout).toHaveAttribute('aria-expanded', 'true');

    await toggle.click();
    await expect(layout).toHaveClass(/mdl-master-collapsed/);
    await expect(master).toBeHidden();
    await expect(layout).toHaveAttribute('aria-expanded', 'false');
    await expect(layout.locator('.detail-view').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/master-collapsed.png' });

    await toggle.click();
    await expect(layout).not.toHaveClass(/mdl-master-collapsed/);
    await expect(master).toBeVisible();

    // programmatic: server-side layout.toggleMaster()
    await page.locator('#toggle-master-btn').click();
    await expect(master).toBeHidden();
    await page.locator('#toggle-master-btn').click();
    await expect(master).toBeVisible();
  });
  test('toggle button is hidden on phone width', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 800 });
    await page.goto(route, { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.master-detail-container').first()).toBeVisible({ timeout: 30_000 });
    await expect(page.locator('.mdl-master-toggle').first()).toBeHidden();
  });
});
