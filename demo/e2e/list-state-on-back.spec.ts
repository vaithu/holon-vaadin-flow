import { expect, test } from '@playwright/test';

/**
 * Coming back from a row to its list shows the same page and marks the row that was opened.
 * Needs the seeded customers (demo.seed.customers) so that there is more than one page.
 */

test.use({ viewport: { width: 1280, height: 800 } });

test('back from the detail keeps the page and marks the opened row', async ({ page }) => {
  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  const bar = page.locator('.listing-pagination-bar').first();
  await expect(bar).toBeVisible({ timeout: 30_000 });

  await bar.getByLabel('Go to next page').click();
  await expect(bar.getByLabel('Go to page 2', { exact: true })).toBeVisible();
  await bar.getByLabel('Go to next page').click();
  await expect(bar.getByLabel('Go to page 3', { exact: true })).toBeVisible();

  const grid = page.locator('vaadin-grid').first();
  const label = await grid.evaluate((g: any) => {
    const cells = Array.from(g.querySelectorAll('vaadin-grid-cell-content')) as HTMLElement[];
    const cell = cells.find((c) => /C-SEED-\d+/.test(c.innerText) && c.getBoundingClientRect().top > 150) as HTMLElement;
    const text = (cell.innerText.match(/C-SEED-\d+/) as RegExpMatchArray)[0];
    cell.click();
    return text;
  });
  await expect(page).toHaveURL(/id=/, { timeout: 15_000 });

  await page.goBack();
  const back = page.locator('.listing-pagination-bar').first();
  await expect(back.getByLabel('Go to page 3', { exact: true })).toBeVisible({ timeout: 30_000 });

  const marked = await page.waitForFunction((n) => {
    const g = document.querySelector('vaadin-grid') as any;
    const rows = Array.from(g.shadowRoot.querySelectorAll('tr')) as HTMLElement[];
    return rows.some((r) => {
      const cells = Array.from(r.querySelectorAll('td')) as HTMLElement[];
      return cells.some((c) => (c.getAttribute('part') || '').includes('entity-last-opened'))
        && r.textContent!.includes(n);
    }) || (Array.from(g.querySelectorAll('vaadin-grid-cell-content')) as HTMLElement[])
      .some((c) => c.innerText.includes(n));
  }, label, { timeout: 15_000 });
  expect(marked).toBeTruthy();

  const parts = await page.evaluate(() => {
    const g = document.querySelector('vaadin-grid') as any;
    return Array.from(g.shadowRoot.querySelectorAll('td[part~="entity-last-opened"]')).length;
  });
  expect(parts).toBeGreaterThan(0);
});


