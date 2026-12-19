import { expect, test, type Page } from '@playwright/test';

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';

const PLATFORMS = [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const;
const WIDTHS = [320, 375, 390];

async function openAlerts(page: Page) {
  await page.goto('/threshold-breakdown-listing', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('.threshold-alert-row').first()).toBeVisible({ timeout: 60_000 });
}

for (const platform of PLATFORMS) {
  for (const width of WIDTHS) {
    test.describe(`threshold alert listing ${platform.name} ${width}px`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        deviceScaleFactor: 2,
        userAgent: platform.userAgent,
      });

      test('renders the database rows without horizontal overflow', async ({ page }, testInfo) => {
        await openAlerts(page);
        const grid = page.locator('.threshold-alert-listing__grid');
        const rows = page.locator('.threshold-alert-row');
        await expect(rows.first()).toContainText('PT-SEN-T2');
        await expect(page.getByText('Temperature sensor T2-Pro')).toBeVisible();
        const listingGrids = page.locator(
          'vaadin-grid.threshold-alert-listing__grid, vaadin-grid.threshold-breakdown__grid',
        );
        for (const listingGrid of await listingGrids.all()) {
          await expect.poll(() => listingGrid.evaluate((element) => {
            const scroller = element.shadowRoot?.querySelector('#scroller');
            const items = element.shadowRoot?.querySelector('#items');
            return scroller && items
              ? scroller.clientHeight - items.getBoundingClientRect().height
              : Number.NEGATIVE_INFINITY;
          })).toBeGreaterThanOrEqual(-1);
        }
        await grid.evaluate((element) => {
          (element as HTMLElement & { scrollToIndex(index: number): void }).scrollToIndex(7);
        });
        await expect(rows.last()).toContainText('NW-WHEEL-12');

        const layout = await page.evaluate(() => ({
          viewport: window.innerWidth,
          document: document.documentElement.scrollWidth,
          rows: [...document.querySelectorAll('.threshold-alert-row')].map((row) => ({
            width: row.clientWidth,
            scrollWidth: row.scrollWidth,
          })),
        }));
        expect(layout.document, `${platform.name} ${width}px page overflow`).toBeLessThanOrEqual(layout.viewport);
        for (const row of layout.rows) {
          expect(row.scrollWidth, `${platform.name} ${width}px alert-row overflow`).toBeLessThanOrEqual(row.width);
        }

        await page.locator('.threshold-alert-listing').screenshot({
          path: testInfo.outputPath(`${platform.name}-${width}-alerts.png`),
        });

        const breakdowns = page.locator('.threshold-listing').filter({
          has: page.locator('.threshold-breakdown__grid'),
        });
        await expect(breakdowns).toHaveCount(2);
        for (const [index, title] of ['Warehouse B · Hamburg', 'Marketing'].entries()) {
          const breakdown = breakdowns.nth(index);
          await breakdown.scrollIntoViewIfNeeded();
          await expect(breakdown.locator('.threshold-breakdown-row').first()).toContainText(title);
          const titleFits = await breakdown.locator('.threshold-location__name').first().evaluate(
            (element) => element.scrollWidth <= element.clientWidth,
          );
          expect(titleFits, `${platform.name} ${width}px primary title clipped`).toBe(true);
          const rowOverflow = await breakdown.locator('.threshold-breakdown-row').evaluateAll((rows) =>
            rows.some((row) => row.scrollWidth > row.clientWidth),
          );
          expect(rowOverflow, `${platform.name} ${width}px breakdown overflow`).toBe(false);
          await breakdown.screenshot({
            path: testInfo.outputPath(`${platform.name}-${width}-breakdown-${index}.png`),
          });
          await breakdown.locator('.threshold-breakdown__grid').evaluate((element, lastIndex) => {
            (element as HTMLElement & { scrollToIndex(index: number): void }).scrollToIndex(lastIndex);
          }, index === 0 ? 2 : 1);
          await expect(breakdown.locator('.threshold-breakdown-row').last()).toContainText(
            index === 0 ? 'Warehouse A · Berlin' : 'Engineering',
          );
        }
        await expect(breakdowns.first()).toContainText('Total on hand · 12 · Need 68 more');
        await expect(breakdowns.last()).toContainText('Total spend · $188,000 · $12k remaining');
      });
    });
  }
}

test.describe('threshold alert listing desktop', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('searches database rows and dispatches row actions', async ({ page }) => {
    await openAlerts(page);
    await expect(page.locator('.threshold-alert-row')).toHaveCount(8);

    const search = page
      .locator('.threshold-alert-listing__bundle vaadin-text-field')
      .locator('input[placeholder="Search SKU, item or warehouse"]');
    await search.fill('NW-WHEEL-12');
    await search.press('Enter');
    await expect(page.locator('.threshold-alert-row').first()).toContainText('NW-WHEEL-12');

    await page.getByRole('button', { name: 'Liquidate' }).click();
    await expect(page.locator('vaadin-notification-card')).toContainText('Liquidate · NW-WHEEL-12');
  });

  test('shows inventory and finance using the core breakdown presentation', async ({ page }, testInfo) => {
    await openAlerts(page);
    const stock = page.locator('.threshold-listing').filter({ hasText: 'Stock by location' });
    const budget = page.locator('.threshold-listing').filter({ hasText: 'Department budgets' });
    await expect(stock.locator('.threshold-breakdown-row')).toHaveCount(3);
    await expect(budget.locator('.threshold-breakdown-row')).toHaveCount(2);
    await expect(stock).toContainText('Total on hand · 12 · Need 68 more');
    await expect(budget).toContainText('Total spend · $188,000 · $12k remaining');
    await expect(budget.locator('.threshold-status--success')).toHaveText('Within budget');
    await expect(budget.locator('.threshold-status--error')).toHaveText('Over budget');
    await expect(stock.locator('.threshold-meter__fill').first()).toHaveAttribute('style', 'width:10%');
    await expect(stock.locator('.threshold-meter__marker').first()).toHaveAttribute('style', 'left:50%');
    await budget.scrollIntoViewIfNeeded();
    await page.screenshot({ path: testInfo.outputPath('desktop-breakdowns.png'), fullPage: true });
  });
});
