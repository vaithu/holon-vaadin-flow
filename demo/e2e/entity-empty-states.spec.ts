import { expect, test } from '@playwright/test';

/**
 * What the entity screens say when there is nothing to show.
 *
 * - No data at all: the list and the detail screen show "No widgets yet" with a create button. The data-less screens
 *   are EmptyEntityListView (/empty-entities) and EmptyEntityDetailView (/empty-entity-detail).
 * - A search or a chip that matches nothing: "No results found", and the rows come back when it is cleared. These use
 *   the seeded suppliers.
 *
 * Screenshots go to target/entity-empty-shots. The first page load after a restart is slow (the frontend is compiled
 * on demand), hence the generous timeouts.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const OUT = 'target/entity-empty-shots';
const LOAD = 120_000;

test.describe.configure({ timeout: 240_000 });

test.describe('desktop, no data', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('the list says there is nothing and offers to create', async ({ page }) => {
    await page.goto('/empty-entities', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('No widgets yet')).toBeVisible({ timeout: LOAD });
    await expect(page.getByText('Add the first one to get started.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'New widget' }).first()).toBeVisible();
    await page.screenshot({ path: `${OUT}/desktop-list.png` });
  });

  test('the detail screen shows the same empty state, not a blank detail', async ({ page }) => {
    await page.goto('/empty-entity-detail', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('No widgets yet')).toBeVisible({ timeout: LOAD });
    await expect(page.getByRole('button', { name: 'New widget' }).first()).toBeVisible();
    await expect(page.getByText('Details', { exact: true })).toHaveCount(0);
    await page.screenshot({ path: `${OUT}/desktop-detail.png` });
  });
});

test.describe('phone, no data', () => {
  test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2, userAgent: IOS_UA });

  test('the list says there is nothing and offers to create', async ({ page }) => {
    await page.goto('/empty-entities', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('No widgets yet')).toBeVisible({ timeout: LOAD });
    await expect(page.getByRole('button', { name: 'New widget' }).first()).toBeVisible();
    await page.screenshot({ path: `${OUT}/phone-list.png` });
  });
});

test.describe('desktop, filtered to nothing', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('a search with no matches says so, and clearing it brings the rows back', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: LOAD });
    const search = page.locator('input[placeholder*="Search by name"]').first();
    await search.fill('zzzzqq');
    await search.press('Enter');
    await expect(page.getByText('No results found')).toBeVisible({ timeout: 30_000 });
    // there is data, so it is the no-results state and not the empty one
    await expect(page.getByText('No suppliers yet')).toBeHidden();
    await page.screenshot({ path: `${OUT}/desktop-no-results.png` });
    await search.fill('');
    await search.press('Enter');
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: 30_000 });
    await expect(page.getByText('No results found')).toBeHidden();
  });

  test('a chip narrows the rows and the next chip restores them', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: LOAD });
    await page.getByText(/^Blocked\s*\d+$/).first().click();
    await expect(page.getByText('S-0007').first()).toBeVisible({ timeout: 30_000 });
    await expect(page.getByText('S-0003')).toHaveCount(0);
    await page.getByText(/^All\s*\d+$/).first().click();
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: 30_000 });
  });
});

test.describe('phone, filtered to nothing', () => {
  test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2, userAgent: IOS_UA });

  test('a search with no matches says so, and clearing it brings the rows back', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: LOAD });
    const search = page.locator('input[placeholder*="Search by name"]').first();
    await search.fill('zzzzqq');
    await search.press('Enter');
    await expect(page.getByText('No results found')).toBeVisible({ timeout: 30_000 });
    await expect(page.getByText('No suppliers yet')).toBeHidden();
    await page.screenshot({ path: `${OUT}/phone-no-results.png` });
    await search.fill('');
    await search.press('Enter');
    await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: 30_000 });
  });
});
