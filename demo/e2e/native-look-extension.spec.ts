import { expect, test } from '@playwright/test';

/**
 * Your own components in the list and detail builders (Products demo views):
 *   list:   .top(() -> component)            under the header, every size
 *           .phoneComponent(item -> row)     the phone row drawn by the caller
 *   detail: .panel(title, item -> component) a panel among the sections
 *           .content(item -> component)      free content below the sections
 * They must render, sit on the platform gutter on a phone, and keep working across navigation.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const GUTTER = 16;

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  test.describe(`custom components, phone, ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
      deviceScaleFactor: 2,
      userAgent: platform.userAgent,
    });

    test('list: top component and your own phone rows', async ({ page }) => {
      await page.goto('/products', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.entity-list__row').first()).toBeVisible({ timeout: 30_000 });

      // the component under the header, on the gutter
      const top = page.locator('.entity-list .entity-list__top');
      await expect(top).toContainText('Prices are shown without tax');
      const topBox = await top.locator('span').boundingBox();
      expect(Math.round(topBox!.x), 'top component starts on the gutter').toBe(GUTTER);

      // the rows are the caller's component (name and "category · price"), with the row padding
      const row = page.locator('.entity-list__row').first();
      await expect(row.locator('span').first()).not.toBeEmpty();
      await expect(row).toContainText('·');
      const rowBox = await row.locator('span').first().boundingBox();
      expect(Math.round(rowBox!.x) - (platform.name === 'ios' ? GUTTER : 0), 'row content starts on the gutter').toBeGreaterThanOrEqual(GUTTER - 1);
      expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);

      // the grid still opens the row on tap
      const name = (await row.locator('span').first().innerText()).trim();
      await row.click();
      await expect(page).toHaveURL(/\/product-detail\?id=/);
      await expect(page.locator('.entity-detail .material-header')).toContainText(name);
    });

    test('detail: tabs with your own content', async ({ page }) => {
      await page.goto('/products', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.entity-list__row').first()).toBeVisible({ timeout: 30_000 });
      const name = (await page.locator('.entity-list__row span').first().innerText()).trim();
      await page.locator('.entity-list__row').first().click();
      await expect(page.locator('.entity-detail vaadin-tabs')).toBeVisible({ timeout: 30_000 });

      const tabs = page.locator('.entity-detail vaadin-tab');
      await expect(tabs).toHaveText(['Overview', 'Activity', 'Notes']);
      // the first tab is the overview: panel and content are visible, no tab content yet
      await expect(page.locator('.entity-detail .iyen-panel', { hasText: 'Pricing' })).toBeVisible();
      await expect(page.locator('.entity-detail__content', { hasText: 'No recent activity' })).toBeHidden();

      // a tab shows its component for this item, and hides the overview
      await tabs.filter({ hasText: 'Activity' }).click();
      const activity = page.locator('.entity-detail__content', { hasText: 'No recent activity' });
      await expect(activity).toBeVisible();
      await expect(activity).toContainText(name);
      await expect(page.locator('.entity-detail .iyen-panel', { hasText: 'Pricing' })).toBeHidden();
      const box = await activity.locator('span').boundingBox();
      expect(Math.round(box!.x), 'tab content starts on the gutter').toBe(GUTTER);
      expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);

      await tabs.filter({ hasText: 'Notes' }).click();
      await expect(page.locator('.entity-detail__content', { hasText: 'No notes yet' })).toBeVisible();
      await expect(activity).toBeHidden();

      // back to the overview
      await tabs.filter({ hasText: 'Overview' }).click();
      await expect(page.locator('.entity-detail .iyen-panel', { hasText: 'Pricing' })).toBeVisible();
    });

    test('detail: your own panel and content', async ({ page }) => {
      await page.goto('/products', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.entity-list__row').first()).toBeVisible({ timeout: 30_000 });
      await page.locator('.entity-list__row').first().click();
      await expect(page.locator('.entity-detail')).toBeVisible({ timeout: 30_000 });
      await page.waitForTimeout(500);

      const panel = page.locator('.entity-detail .iyen-panel', { hasText: 'Pricing' });
      await expect(panel).toBeVisible();
      await expect(panel.locator('.entity-detail__custom')).toContainText('List price');
      const custom = await panel.locator('.entity-detail__custom span').boundingBox();
      expect(Math.round(custom!.x), 'panel content sits one gutter inside the card').toBeGreaterThanOrEqual(GUTTER);

      const content = page.locator('.entity-detail .entity-detail__content');
      await expect(content).toContainText('Created');
      const contentBox = await content.locator('span').boundingBox();
      expect(Math.round(contentBox!.x), 'free content starts on the gutter').toBe(GUTTER);
      expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);

      // back goes to the real list route, and your components are there again
      await page.locator('.entity-detail__back').click();
      await expect(page).toHaveURL(/\/products$/);
      await expect(page.locator('.entity-list .entity-list__top')).toContainText('Prices are shown without tax');
    });
  });
}

test.describe('custom components, desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('the same components appear on desktop', async ({ page }) => {
    await page.goto('/products', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.entity-list .entity-list__top')).toContainText('Prices are shown without tax', { timeout: 30_000 });
    // the desktop table keeps its columns: your phone row is a phone-only choice
    await expect(page.locator('.entity-list__row')).toHaveCount(0);

    await page.goto('/product-detail', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.entity-detail__custom').first()).toContainText('List price', { timeout: 30_000 });
    await expect(page.locator('.entity-detail__content').first()).toContainText('Created');

    // tabs with content work on desktop too
    await expect(page.getByRole('tab', { name: 'Overview' })).toBeVisible();
    await expect(page.getByRole('tab', { name: 'Activity' })).toBeVisible();
    await page.getByRole('tab', { name: 'Notes' }).click();
    await expect(page.locator('.entity-detail__content', { hasText: 'No notes yet' })).toBeVisible();
    await expect(page.locator('.entity-detail__custom').first()).toBeHidden();
    await page.getByRole('tab', { name: 'Overview' }).click();
    await expect(page.locator('.entity-detail__custom').first()).toBeVisible();
  });
});
