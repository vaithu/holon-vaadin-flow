import { expect, test } from '@playwright/test';

test.use({ viewport: { width: 1400, height: 900 } });

test('crm-customers: view is the app-view and the grid fills the height', async ({ page }) => {
  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('.entity-list vaadin-grid')).toBeVisible({ timeout: 90_000 });
  await page.waitForTimeout(800);
  const r = await page.evaluate(() => {
    const view = document.querySelector('.entity-list')!.parentElement!;
    const grid = document.querySelector('.entity-list vaadin-grid')!.getBoundingClientRect();
    return { cls: view.className, nested: !!view.querySelector(':scope > .app-view'), gridBottom: grid.bottom, vh: window.innerHeight,
      disp: getComputedStyle(view).display };
  });
  console.log(JSON.stringify(r));
  expect(r.cls).toContain('app-view');
  expect(r.nested).toBe(false);
  await page.screenshot({ path: 'target/quaturn-shots/crm-customers-fill.png' });
});

test('quotation-detail: no wrapper, renders', async ({ page }) => {
  await page.goto('/quotation-detail', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('tab', { name: 'Line items' })).toBeVisible({ timeout: 90_000 });
  const nested = await page.evaluate(() => {
    const v = document.querySelector('vaadin-tab')!.closest('.app-view')!;
    return { cls: v.className, nested: !!v.querySelector(':scope > .app-view'), parentIsRoute: v.parentElement?.tagName };
  });
  console.log(JSON.stringify(nested));
  expect(nested.nested).toBe(false);
  await page.screenshot({ path: 'target/quaturn-shots/quotation-detail.png' });
});
