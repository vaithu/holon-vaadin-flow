import { expect, test, type Page } from '@playwright/test';

const platforms = [
  { name: 'ios', userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Version/17.4 Mobile/15E148 Safari/604.1' },
  { name: 'android', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36' },
];

async function settled(page: Page) {
  await expect.poll(() => page.evaluate(() =>
    [...document.querySelectorAll<HTMLLinkElement>('link[rel="stylesheet"]')]
      .every(link => link.sheet !== null))).toBe(true);
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all([...document.images].map(image => image.decode()));
    window.getSelection()?.removeAllRanges();
  });
  expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
  await expect(page.getByText('Internal error', { exact: true })).toHaveCount(0);
  await expect(page.getByText('Reached end of data', { exact: true })).not.toBeVisible();
}

for (const platform of platforms) {
  for (const width of [320, 375, 390]) {
    test.describe(`jewellery ${platform.name} ${width}`, () => {
      test.use({ viewport: { width, height: 844 }, isMobile: true, hasTouch: true,
        userAgent: platform.userAgent });

      test('read-only inventory, detail, valuation, certificates and collection', async ({ page }) => {
        test.setTimeout(120_000);
        const errors: string[] = [];
        const piece = (name: string) => page.locator('.entity-list__row')
          .getByText(name, { exact: true }).filter({ visible: true });
        page.on('pageerror', error => errors.push(error.message));
        await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'light'));
        const shot = async (name: string) => {
          await settled(page);
          await expect(page).toHaveScreenshot(`${name}-${platform.name}-${width}.png`,
            { animations: 'disabled', maxDiffPixels: 100 });
        };

        await page.goto('/jewellery-inventory');
        await expect(piece('Aurora solitaire ring')).toBeVisible();
        await shot('inventory');

        await expect(page.getByRole('textbox', { name: 'Search', exact: true })).toBeVisible();
        await page.getByRole('button', { name: 'Sort records', exact: true }).click();
        await page.getByRole('menuitem', { name: 'Price: low to high', exact: true }).click();
        await expect(piece('Everyday gold bangle')).toBeVisible();
        await page.getByRole('button', { name: 'Sort records', exact: true }).click();
        await page.getByRole('menuitem', { name: 'Stock code', exact: true }).click();
        const search = page.getByRole('textbox', { name: 'Search', exact: true });
        await search.fill('no-such-piece');
        await search.press('Enter');
        await expect(page.getByText('No results found', { exact: true })).toBeVisible();
        await expect(piece('Aurora solitaire ring')).toHaveCount(0);
        await search.fill('Aurora');
        await search.press('Enter');
        await expect(piece('Aurora solitaire ring')).toBeVisible();
        await expect(piece('Heritage gold necklace')).toHaveCount(0);
        await search.fill('');
        await search.press('Enter');
        await page.getByRole('button', { name: 'Bangles', exact: true }).click();
        await expect(piece('Lotus diamond bangle')).toBeVisible();
        await expect(piece('Aurora solitaire ring')).toHaveCount(0);
        await page.getByRole('button', { name: 'Necklaces', exact: true }).click();
        await expect(piece('Heritage gold necklace')).toBeVisible();
        await page.getByRole('button', { name: 'All pieces', exact: true }).click();
        await expect(page.getByText('6 pieces', { exact: true })).toBeVisible();
        await page.locator('.entity-list__feed')
          .evaluate((feed: HTMLElement & { scrollToIndex(index: number): void }) => feed.scrollToIndex(6));
        await piece('Heirloom pendant necklace').scrollIntoViewIfNeeded();
        await expect(piece('Heirloom pendant necklace')).toBeInViewport();
        await page.locator('.entity-list__feed').evaluate(element => element.scrollTop = 0);
        await page.getByRole('button', { name: 'Rings', exact: true }).click();
        await expect(piece('Heritage gold necklace')).toHaveCount(0);
        await expect(piece('Celeste diamond ring')).toBeVisible();

        await piece('Aurora solitaire ring').click();
        await expect(page).toHaveURL(/jewellery-inventory-item\?id=JW-1001/);
        await expect(page.getByRole('tab', { name: 'Valuation', exact: true })).toBeVisible();
        await shot('detail');
        await page.getByRole('tab', { name: 'Valuation', exact: true }).click();
        await expect(page.locator('.entity-detail')).toHaveClass(/entity-detail--compact/);
        expect((await page.locator('.entity-detail__cover').boundingBox())!.height).toBeLessThan(140);
        await expect(page.getByText('Appraisal status', { exact: true })).toBeVisible();
        const chart = page.locator('canvas');
        await expect(chart).toBeVisible();
        await expect.poll(() => chart.evaluate((canvas: HTMLCanvasElement) =>
          canvas.getContext('2d')!.getImageData(0, 0, canvas.width, canvas.height)
            .data.some((value, index) => index % 4 === 3 && value > 0))).toBe(true);
        await shot('valuation');

        await page.getByRole('button', { name: 'View price breakdown', exact: true }).click();
        await expect(page.getByRole('dialog')).toBeVisible();
        await expect(page.getByText('Craftsmanship / stones', { exact: true })).toBeVisible();
        await shot('breakdown-sheet');
        await page.getByRole('button', { name: 'Close breakdown', exact: true }).click();
        await expect(page.getByRole('dialog')).not.toBeVisible();

        await page.getByRole('tab', { name: 'Certificates', exact: true }).click();
        await expect(page.getByText('Sample only', { exact: true })).toBeVisible();
        await shot('certificates');
        await page.getByRole('button', { name: 'View sample certificate', exact: true }).click();
        await expect(page.getByRole('dialog')).toBeVisible();
        await expect(page.getByText('Not independently verified', { exact: true })).toBeVisible();
        await shot('certificate-sheet');
        await page.getByRole('button', { name: 'Close record', exact: true }).click();
        await expect(page.getByRole('dialog')).not.toBeVisible();
        await page.getByRole('tab', { name: 'Overview', exact: true }).click();
        await expect(page.locator('.entity-detail')).not.toHaveClass(/entity-detail--compact/);
        await expect(page.locator('.entity-detail__cover > img')).toBeVisible();
        await page.getByRole('button', { name: 'Inventory', exact: true }).click();
        await expect(page).toHaveURL(/\/jewellery-inventory$/);
        await expect(piece('Aurora solitaire ring')).toBeVisible();

        await page.getByRole('link', { name: 'Collection', exact: true }).click();
        await expect(page.getByText('Total retail stock', { exact: true })).toBeVisible();
        await expect(piece('Aurora solitaire ring')).toBeVisible();
        await shot('collection');
        const thumbnail = page.locator('.entity-media-card--thumbnail').first();
        await expect(thumbnail.locator('.st-badge')).toBeVisible();
        expect(await thumbnail.evaluate(element => element.getBoundingClientRect().height)).toBeLessThanOrEqual(128);
        await expect(thumbnail.locator('.entity-media-card__value')).toHaveText(['€2,480.00', '4.8 g', '18K gold']);
        await expect(page.getByRole('button', { name: /save|delete|reserve|purchase/i })).toHaveCount(0);
        await page.goto('/jewellery-inventory-item?id=JW-1001');
        await expect(page.getByRole('tab', { name: 'Overview', exact: true })).toHaveAttribute('selected', '');
        await shot('detail');
        expect(errors).toEqual([]);
      });
    });
  }
}

test('jewellery desktop keeps table, split detail and content tabs', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto('/jewellery-inventory');
  await expect(page.getByText('Aurora solitaire ring', { exact: true })).toBeVisible();
  await settled(page);
  await expect(page).toHaveScreenshot('inventory-desktop.png', { animations: 'disabled', maxDiffPixels: 100 });
  const price = page.locator('vaadin-grid-sorter').filter({ hasText: 'Retail price (EUR)' });
  await price.click();
  await expect(price).toHaveAttribute('direction', 'asc');
  await expect.poll(async () => {
    const cheaper = await page.getByRole('gridcell', { name: 'Everyday gold bangle', exact: true }).boundingBox();
    const costlier = await page.getByRole('gridcell', { name: 'Aurora solitaire ring', exact: true }).boundingBox();
    return cheaper !== null && costlier !== null && cheaper.y < costlier.y;
  }).toBe(true);
  await page.getByText('Aurora solitaire ring', { exact: true }).click();
  await expect(page.getByRole('tab', { name: 'Valuation', exact: true })).toBeVisible();
  await settled(page);
  await expect(page).toHaveScreenshot('detail-desktop.png', { animations: 'disabled', maxDiffPixels: 100 });
  await page.getByRole('button', { name: 'Price breakdown', exact: true }).click();
  await expect(page.getByRole('dialog')).toBeVisible();
  await page.getByRole('button', { name: 'Close breakdown', exact: true }).click();
});
