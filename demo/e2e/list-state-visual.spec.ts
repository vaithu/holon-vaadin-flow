import { expect, test } from '@playwright/test';

/** Visual check of the list state kept on back: desktop page, sort, search and mark; phone chip and mark. Shots in target/list-state-shots. */

const OUT = 'target/list-state-shots';
const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';

test.describe('desktop', () => {
  test.use({ viewport: { width: 1280, height: 800 } });

  test('page, sort and search survive; opened row is marked', async ({ page }) => {
    await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
    const bar = page.locator('.listing-pagination-bar').first();
    await expect(bar).toBeVisible({ timeout: 30_000 });
    await page.getByPlaceholder(/Search by name/).last().fill('Acme');
    await page.waitForTimeout(1200);
    await page.locator('vaadin-grid-sorter', { hasText: /ARR/i }).first().click();
    await page.waitForTimeout(800);
    await bar.getByLabel('Go to next page').click();
    await expect(bar.getByLabel('Go to page 2', { exact: true })).toBeVisible();
    await page.waitForTimeout(600);
    await page.screenshot({ path: `${OUT}/desktop-1-before.png` });

    const first = await page.locator('vaadin-grid').first().evaluate((g: any) => {
      const c = (Array.from(g.querySelectorAll('vaadin-grid-cell-content')) as HTMLElement[])
        .find((x) => /C-SEED-\d+/.test(x.innerText))!;
      const t = (c.innerText.match(/C-SEED-\d+/) as RegExpMatchArray)[0];
      c.click();
      return t;
    });
    await expect(page).toHaveURL(/id=/, { timeout: 15_000 });
    await page.goBack();
    await expect(page.locator('.listing-pagination-bar').first().getByLabel('Go to page 2', { exact: true }))
      .toBeVisible({ timeout: 30_000 });
    await expect(page.getByPlaceholder(/Search by name/).last()).toHaveValue('Acme');
    await expect(page.locator('vaadin-grid-sorter[direction]').first()).toBeVisible();
    await expect.poll(() => page.evaluate(() =>
      (document.querySelector('vaadin-grid') as any).shadowRoot.querySelectorAll('td[part~="entity-last-opened"]').length))
      .toBeGreaterThan(0);
    expect(first).toBeTruthy();
    await page.screenshot({ path: `${OUT}/desktop-2-back.png` });
  });
});

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  for (const width of [320, 390]) {
    test.describe(`phone ${platform.name} ${width}`, () => {
      test.use({ viewport: { width, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 2,
        userAgent: platform.userAgent });

      test('chip kept and opened row marked', async ({ page }) => {
        await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
        await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 60_000 });
        await page.getByRole('button', { name: 'Overdue', exact: true }).click();
        await page.waitForTimeout(1000);
        await page.locator('.entity-list .entity-media-card').nth(1).click();
        await expect(page).toHaveURL(/id=/, { timeout: 15_000 });
        await page.waitForTimeout(800);
        await page.goBack();
        await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
        await expect(page.getByRole('button', { name: 'Overdue', exact: true })).toHaveClass(/chip-btn--active/);
        await expect(page.locator('.entity-last-opened')).toHaveCount(1);
        await page.waitForTimeout(800);
        expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: `${OUT}/${platform.name}-${width}-back.png` });
      });
    });
  }
}
