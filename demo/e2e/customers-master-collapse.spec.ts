import { expect, test } from '@playwright/test';

const route = '/crm-customers/1';

test.describe('customers master pane collapse', () => {
  test('collapse button next to New collapses the master, expand button restores it', async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto(route, { waitUntil: 'domcontentloaded' });

    const layout = page.locator('.master-detail-container').first();
    const master = layout.locator('.master-view').first();
    const collapse = master.locator('.mdl-master-collapse').first();
    const expand = layout.locator('.mdl-master-expand').first();

    await expect(master).toBeVisible({ timeout: 30_000 });
    await expect(collapse).toBeVisible();
    await expect(collapse).toHaveAttribute('aria-label', 'Collapse list');
    await collapse.hover();
    await expect(collapse).toHaveAccessibleDescription('Collapse list');
    await expect(master.getByRole('button', { name: 'New customer' })).toBeVisible();
    await expect(expand).toBeHidden();
    await page.screenshot({ path: 'test-results/customers-expanded.png' });

    await collapse.click();
    await expect(layout).toHaveClass(/mdl-master-collapsed/);
    await expect(master).toBeHidden();
    await expect(expand).toBeVisible();
    await expect(expand).toHaveAttribute('aria-label', 'Expand list');
    await expand.hover();
    await expect(expand).toHaveAccessibleDescription('Expand list');
    await expect(layout.locator('.detail-view').first()).toBeVisible();
    await page.screenshot({ path: 'test-results/customers-collapsed.png' });

    await expand.click();
    await expect(master).toBeVisible();
    await expect(expand).toBeHidden();
  });

  test('no collapse button on phone', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 800 });
    await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
    await page.waitForTimeout(3000);
    await expect(page.locator('.mdl-master-collapse')).toHaveCount(0);
  });
});
