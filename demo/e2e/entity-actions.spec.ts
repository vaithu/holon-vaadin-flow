import { expect, test, type Page } from '@playwright/test';

/**
 * The ellipsis menus of the entity screens, shown on Suppliers:
 * - the table has a trailing actions column whose horizontal-ellipsis button opens the entries that apply to the row
 *   (EntityListBuilder.rowAction / destructiveRowAction);
 * - the detail header has the same kind of button (EntityDetailBuilder.menuAction / destructiveMenuAction), and the
 *   phone top bar's "more" menu carries the same entries.
 * Each test that changes a supplier changes it back, so the spec can run again on the same data.
 *
 * Screenshots go to target/entity-actions-shots. The first page load after a restart is slow, hence the timeouts.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const OUT = 'target/entity-actions-shots';
const LOAD = 120_000;

test.describe.configure({ timeout: 240_000 });

/** The ellipsis button of the first row's menu. */
function rowMenuButton(page: Page) {
  return page.locator('button.holon-action-menu__trigger').first();
}

/** Marks the header's menu button, to tell when the screen has replaced the menu. */
async function markMenuStale(page: Page) {
  await page.locator('.entity-detail__menu vaadin-menu-bar-button').first().evaluate((el) => el.setAttribute('data-stale', ''));
}

async function expectMenuRebuilt(page: Page) {
  await expect(page.locator('.entity-detail__menu vaadin-menu-bar-button[data-stale]')).toHaveCount(0, { timeout: 30_000 });
  await expect(page.locator('.entity-detail__menu vaadin-menu-bar-button').first()).toBeVisible();
}

/** The number on a chip such as "On hold 2". */
async function chipCount(page: Page, label: string): Promise<number> {
  const text = await page.locator('button.chip-btn', { hasText: label }).first().textContent();
  return Number((text ?? '').replace(/D+/g, ''));
}

test.describe('desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('the table has an ellipsis actions column with the entries that apply to each row', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: LOAD });

    // one horizontal-ellipsis menu per row
    const menus = page.locator('vaadin-grid-cell-content button.holon-action-menu__trigger');
    await expect(menus.first()).toBeVisible();
    expect(await menus.count()).toBeGreaterThan(1);
    await expect(page.locator('button.holon-action-menu__trigger vaadin-icon[src$="/lucide/ellipsis.svg"]').first()).toBeAttached();

    // an Active supplier can be put on hold or blocked, but not reactivated
    await rowMenuButton(page).click();
    await expect(page.getByRole('menuitem', { name: 'Put on hold' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Block' })).toBeVisible();
    // the menu is drawn in the top layer: the first row sits under the table header and inside a clipping grid, yet the
    // whole panel is on screen
    await expect(page.locator('.holon-action-menu__panel:popover-open')).toBeInViewport({ ratio: 1 });
    await expect(page.getByRole('menuitem', { name: 'Reactivate' })).toHaveCount(0);
    await page.screenshot({ path: `${OUT}/desktop-list-menu.png` });
    // opening the menu does not open the row
    expect(page.url()).toMatch(/\/suppliers$/);
  });

  test('an action changes the row and the chip counts, and can be undone from the same menu', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: LOAD });
    const before = await chipCount(page, 'On hold');

    await rowMenuButton(page).click();
    await page.getByRole('menuitem', { name: 'Put on hold' }).click();
    await expect.poll(() => chipCount(page, 'On hold'), { timeout: 30_000 }).toBe(before + 1);
    // the table is built again after an action: wait until its first row shows the new status before using the menu
    await expect(page.locator('.crm-pill').first()).toHaveText('On hold', { timeout: 30_000 });

    // the same row now offers Reactivate and no longer Put on hold
    await rowMenuButton(page).click();
    await expect(page.getByRole('menuitem', { name: 'Reactivate' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Put on hold' })).toHaveCount(0);
    await page.getByRole('menuitem', { name: 'Reactivate' }).click();
    await expect.poll(() => chipCount(page, 'On hold'), { timeout: 30_000 }).toBe(before);
    await expect(page.locator('.crm-pill').first()).toHaveText('Active', { timeout: 30_000 });
  });

  test('the detail header has the ellipsis menu, and it follows the item after an action', async ({ page }) => {
    await page.goto('/supplier-detail', { waitUntil: 'domcontentloaded' });
    const menuButton = page.locator('.entity-detail__menu vaadin-menu-bar-button').first();
    await expect(menuButton).toBeVisible({ timeout: LOAD });
    await expect(page.locator('.entity-detail__menu vaadin-icon[src$="/lucide/ellipsis.svg"]')).toBeAttached();

    // the first supplier is Active: Put on hold and Block, no Reactivate
    await menuButton.click();
    await expect(page.getByRole('menuitem', { name: 'Put on hold' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Block' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Reactivate' })).toHaveCount(0);
    await page.screenshot({ path: `${OUT}/desktop-detail-menu.png` });

    // after an action the screen builds the menu again for the supplier as it is now
    await markMenuStale(page);
    await page.getByRole('menuitem', { name: 'Put on hold' }).click();
    await expectMenuRebuilt(page);
    await menuButton.click();
    await expect(page.getByRole('menuitem', { name: 'Reactivate' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Put on hold' })).toHaveCount(0);

    // and the way back restores it
    await markMenuStale(page);
    await page.getByRole('menuitem', { name: 'Reactivate' }).click();
    await expectMenuRebuilt(page);
    await menuButton.click();
    await expect(page.getByRole('menuitem', { name: 'Put on hold' })).toBeVisible();
    await page.keyboard.press('Escape');
  });
});

test.describe('phone', () => {
  test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2, userAgent: IOS_UA });

  test('rows have no actions column: the table is a desktop layout', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: LOAD });
    await expect(page.locator('.holon-action-menu')).toHaveCount(0);
  });

  test('the more menu of the detail top bar carries the same entries', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: LOAD });
    await page.locator('.entity-list .mli').first().click();
    const more = page.locator('.entity-detail__more vaadin-menu-bar-button').first();
    await expect(more).toBeVisible({ timeout: 60_000 });
    await more.click();
    await expect(page.getByRole('menuitem', { name: 'Put on hold' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Block' })).toBeVisible();
    await page.screenshot({ path: `${OUT}/phone-detail-menu.png` });
  });
});
