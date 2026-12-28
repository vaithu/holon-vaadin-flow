import { expect, test, type Page } from '@playwright/test';

/**
 * Bulk actions on the entity list (EntityListBuilder.bulkAction / destructiveBulkAction), shown on Suppliers: a
 * checkbox column, and once rows are ticked the table's toolbar shows the count, a Clear button and the actions. Each
 * action is enabled only while every ticked row is one it applies to. The test that changes suppliers changes them
 * back, so the spec can run again on the same data. Screenshots go to target/entity-bulk-shots.
 *
 * The first page of Suppliers (by name) is: S-0003 Active, S-0012 Pending, S-0011 On hold, S-0002 Active, S-0009 Active,
 * S-0007 Blocked, ... so rows 0 and 3 are Active, row 1 is Pending and row 2 is On hold.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const OUT = 'target/entity-bulk-shots';
const LOAD = 120_000;

test.describe.configure({ timeout: 240_000 });

/** The number on a chip such as "On hold 2". */
async function chipCount(page: Page, label: string): Promise<number> {
  const text = await page.locator('button.chip-btn', { hasText: label }).first().textContent();
  return Number((text ?? '').replace(/\D+/g, ''));
}

/** The checkbox of the nth row of the table. */
function rowCheckbox(page: Page, row: number) {
  return page.locator('vaadin-grid-cell-content vaadin-checkbox').nth(row + 1); // the first one is "select all" in the header
}

/** The toolbar buttons of the bulk actions. */
function putOnHold(page: Page) {
  return page.getByRole('button', { name: 'Put on hold' });
}
function reactivate(page: Page) {
  return page.getByRole('button', { name: 'Reactivate' });
}
function block(page: Page) {
  return page.getByRole('button', { name: 'Block', exact: true }); // exact: the "Blocked" chip is a button too
}

test.describe('desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('rows have checkboxes; ticking one shows the actions, enabled for the rows they apply to, and does not open the row', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: LOAD });
    await expect(rowCheckbox(page, 0)).toBeVisible();

    // nothing ticked: no bulk actions in the toolbar
    await expect(putOnHold(page)).toBeHidden();

    // an Active supplier: it can be put on hold or blocked, not reactivated
    await rowCheckbox(page, 0).click();
    await expect(putOnHold(page)).toBeVisible();
    await expect(putOnHold(page)).toBeEnabled();
    await expect(block(page)).toBeEnabled();
    await expect(reactivate(page)).toBeVisible();
    await expect(reactivate(page)).toBeDisabled();
    await expect(page.locator('.grid-toolbar__selection-info')).toContainText('1');
    expect(page.url()).toMatch(/\/suppliers$/); // ticking a row does not open it
    await page.screenshot({ path: `${OUT}/desktop-selected-active.png` });

    // an On hold supplier instead: the other way round
    await rowCheckbox(page, 0).click();
    await rowCheckbox(page, 2).click();
    await expect(reactivate(page)).toBeEnabled();
    await expect(putOnHold(page)).toBeDisabled();
    await expect(block(page)).toBeEnabled();
    await page.screenshot({ path: `${OUT}/desktop-selected-on-hold.png` });

    // Clear unticks everything and hides the actions again
    await page.locator('.grid-toolbar__selection-info').locator('..').getByRole('button').first().click();
    await expect(putOnHold(page)).toBeHidden();
  });

  test('an action needs every ticked row to qualify', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: LOAD });

    // Active and Pending: not both can be put on hold, so the button is disabled; neither can be reactivated
    await rowCheckbox(page, 0).click();
    await rowCheckbox(page, 1).click();
    await expect(page.locator('.grid-toolbar__selection-info')).toContainText('2');
    await expect(putOnHold(page)).toBeDisabled();
    await expect(reactivate(page)).toBeDisabled();
    // but both can be blocked
    await expect(block(page)).toBeEnabled();
    await page.screenshot({ path: `${OUT}/desktop-mixed.png` });

    // adding an On hold row to the Active one keeps Block, and still nothing else
    await rowCheckbox(page, 1).click();
    await rowCheckbox(page, 2).click();
    await expect(putOnHold(page)).toBeDisabled();
    await expect(reactivate(page)).toBeDisabled();
    await expect(block(page)).toBeEnabled();
  });

  test('a bulk action acts on all the ticked rows', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: LOAD });
    const before = await chipCount(page, 'On hold');

    // rows 0 and 3 are both Active: put both on hold
    await rowCheckbox(page, 0).click();
    await rowCheckbox(page, 3).click();
    await expect(putOnHold(page)).toBeEnabled();
    await putOnHold(page).click();

    // the table is built again: no ticks, and two more suppliers on hold
    await expect.poll(() => chipCount(page, 'On hold'), { timeout: 30_000 }).toBe(before + 2);
    await expect(putOnHold(page)).toBeHidden();

    // the way back: the same two rows are on hold now, so Reactivate is the action that applies to them
    await expect(page.locator('.crm-pill').first()).toHaveText('On hold', { timeout: 30_000 });
    await rowCheckbox(page, 0).click();
    await rowCheckbox(page, 3).click();
    await expect(reactivate(page)).toBeEnabled();
    await expect(putOnHold(page)).toBeDisabled();
    await reactivate(page).click();
    await expect.poll(() => chipCount(page, 'On hold'), { timeout: 30_000 }).toBe(before);
  });
});

test.describe('phone', () => {
  test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2, userAgent: IOS_UA });

  test('rows have no checkboxes: selection is part of the desktop table', async ({ page }) => {
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: LOAD });
    await expect(page.locator('vaadin-grid-cell-content vaadin-checkbox')).toHaveCount(0);
  });
});
