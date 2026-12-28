import { expect, test, type Locator, type Page } from '@playwright/test';

/**
 * onDesktop / onMobile on MaterialHeader.
 * Rules: mode = current device -> only the matching lambda runs;
 *        no mode set          -> both run.
 */
const DESKTOP = { width: 1280, height: 800 };
const PHONE = { width: 390, height: 844 };

async function open(page: Page, viewport: { width: number; height: number }): Promise<void> {
  await page.setViewportSize(viewport);
  await page.goto('/material-header');
  await expect(page.locator('.material-header').first()).toBeVisible();
}

/** The header whose headline starts with the given text. */
function header(page: Page, headline: string): Locator {
  return page.locator('.material-header', { hasText: headline });
}

test.describe('MaterialHeader onDesktop / onMobile', () => {
  test('desktop: device-mode header shows the desktop button and no overflow menu', async ({ page }) => {
    await open(page, DESKTOP);
    const h = header(page, 'Follows the device');
    await h.scrollIntoViewIfNeeded();
    await expect(h.getByRole('button', { name: 'Invite user (desktop)' })).toBeVisible();
    await expect(h.locator('.material-header__overflow')).toHaveCount(0);
  });

  test('mobile: device-mode header shows only the overflow menu', async ({ page }) => {
    await open(page, PHONE);
    const h = header(page, 'Follows the device');
    await h.scrollIntoViewIfNeeded();
    await expect(h.getByRole('button', { name: 'Invite user (desktop)' })).toHaveCount(0);
    const more = h.locator('.material-header__overflow');
    await expect(more).toBeVisible();
    // pinned top-right of the header, not wrapped below the title
    const box = (await more.boundingBox())!;
    const hb = (await h.boundingBox())!;
    expect(box.x + box.width).toBeGreaterThan(hb.x + hb.width - 60);
    expect(box.y).toBeLessThan(hb.y + 40);
    await more.click();
    await expect(page.getByRole('menuitem', { name: 'Invite user (mobile)' })).toBeVisible();
  });

  test('no mode set: both the desktop button and the overflow menu are added', async ({ page }) => {
    for (const vp of [DESKTOP, PHONE]) {
      await open(page, vp);
      const h = header(page, 'No mode set');
      await h.scrollIntoViewIfNeeded();
      await expect(h.getByRole('button', { name: 'Invite user (desktop)' })).toBeVisible();
      await expect(h.locator('.material-header__overflow')).toBeVisible();
    }
  });

  test('single trailing(): buttons inline on desktop, menu items on mobile', async ({ page }) => {
    await open(page, DESKTOP);
    let h = header(page, 'Sensor catalogue');
    await h.scrollIntoViewIfNeeded();
    for (const name of ['Share', 'Archive', 'Edit']) {
      await expect(h.getByRole('button', { name })).toBeVisible();
    }
    await expect(h.locator('.material-header__overflow')).toHaveCount(0);

    await open(page, PHONE);
    h = header(page, 'Sensor catalogue');
    await h.scrollIntoViewIfNeeded();
    for (const name of ['Share', 'Archive', 'Edit']) {
      await expect(h.getByRole('button', { name })).toHaveCount(0);
    }
    await h.locator('.material-header__overflow').click();
    for (const name of ['Share', 'Archive', 'Edit']) {
      await expect(page.getByRole('menuitem', { name })).toBeVisible();
    }
  });

  test('forced mobile: menu rows keep the button icons', async ({ page }) => {
    await open(page, DESKTOP);
    const overflows = page.locator('.material-header__overflow');
    const last = overflows.last();
    await last.scrollIntoViewIfNeeded();
    await last.click();
    const items = page.locator('vaadin-context-menu-item');
    await expect(items).toHaveCount(3);
    for (const item of await items.all()) {
      await expect(item.locator('vaadin-icon')).toHaveCount(1);
    }
  });

  test('mobile: trailing buttons do not overlap the title', async ({ page }) => {
    await open(page, PHONE);
    const h = header(page, 'No mode set');
    await h.scrollIntoViewIfNeeded();
    const title = (await h.locator('h3').boundingBox())!;
    const btn = (await h.getByRole('button', { name: 'Invite user (desktop)' }).boundingBox())!;
    expect(btn.y).toBeGreaterThanOrEqual(title.y + title.height - 1);
  });

  test('page has no horizontal overflow on a phone', async ({ page }) => {
    await open(page, PHONE);
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow).toBeLessThanOrEqual(0);
  });
});
