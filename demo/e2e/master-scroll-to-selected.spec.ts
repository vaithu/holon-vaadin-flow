import { expect, test, type Page } from '@playwright/test';

/**
 * Opening a row far down a lazy master list must bring that row into view in the master grid when the
 * detail screen loads (index lookup plus scrollToIndex), not leave it off-screen.
 */

test.use({ viewport: { width: 1280, height: 380 } });

async function gridState(page: Page, name: string) {
  return page.evaluate((n) => {
    const grid = document.querySelector('vaadin-grid') as any;
    const box = grid.getBoundingClientRect();
    const cell = Array.from(grid.querySelectorAll('vaadin-grid-cell-content')).find((c: any) =>
      c.textContent?.includes(n)) as HTMLElement | undefined;
    if (!cell) return { rendered: false, visible: false, box: box.height };
    const r = cell.getBoundingClientRect();
    return { rendered: true, visible: r.top >= box.top && r.bottom <= box.bottom + 1, box: box.height };
  }, name);
}

test('detail screen scrolls the master grid to the opened row', async ({ page }) => {
  await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
  const grid = page.locator('vaadin-grid').first();
  await expect(grid).toBeVisible({ timeout: 30_000 });
  await expect(grid.locator('vaadin-grid-cell-content').first()).toBeVisible();

  await grid.evaluate((g: any) => g.scrollToIndex(g.size - 1));
  await page.waitForTimeout(800);

  // click the last rendered row (highest index)
  const label = await grid.evaluate((g: any) => {
    const cells = Array.from(g.querySelectorAll('vaadin-grid-cell-content')) as HTMLElement[];
    const box = g.getBoundingClientRect();
    const shown = cells.filter((c) => {
      const r = c.getBoundingClientRect();
      return r.height > 0 && r.top >= box.top && r.bottom <= box.bottom && /C-(?:2026|SEED)-\d+/.test(c.innerText);
    });
    const content = shown.sort((a, b) => b.getBoundingClientRect().top - a.getBoundingClientRect().top)[0];
    const text = (content.innerText.match(/C-(?:2026|SEED)-\d+/) as RegExpMatchArray)[0];
    content.click();
    return text;
  });
  expect(label).toBeTruthy();

  await expect(page).toHaveURL(/crm-customer-detail|id=/, { timeout: 15_000 });

  await expect.poll(async () => (await gridState(page, label)).visible, { timeout: 15_000 }).toBe(true);
});
