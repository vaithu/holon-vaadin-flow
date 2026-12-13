import { expect, test } from '@playwright/test';

const platforms = [
  { name: 'ios', userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Version/17.4 Mobile/15E148 Safari/604.1' },
  { name: 'android', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36' },
];

for (const platform of platforms) {
  for (const width of [320, 375, 390]) {
    test.describe(`scrolling content ${platform.name} ${width}`, () => {
      test.use({ viewport: { width, height: 844 }, isMobile: true, hasTouch: true,
        userAgent: platform.userAgent });

      test('list controls and records share one lazy scrolling surface', async ({ page }) => {
        await page.goto('/jewellery-collection');
        const feed = page.locator('.entity-list__feed');
        const summary = page.getByText('Total retail stock', { exact: true });
        const navigation = page.locator('.bottom-tab-bar');
        await expect(summary).toBeInViewport();
        const summaryTop = (await summary.boundingBox())!.y;
        const navTop = (await navigation.boundingBox())!.y;
        await feed.hover();
        await page.mouse.wheel(0, 650);
        await expect.poll(async () => (await summary.boundingBox())!.y).toBeLessThan(summaryTop - 300);
        await expect(summary).not.toBeInViewport();
        expect((await navigation.boundingBox())!.y).toBeCloseTo(navTop, 0);
        expect(await page.locator('.entity-list__row').count()).toBeLessThan(100);
        await expect(page.locator('.listing-bundle-grid')).toHaveCount(0);
        await feed.evaluate(element => element.scrollTop = 0);
        await expect(summary).toBeInViewport();
        const search = page.getByRole('textbox', { name: 'Search', exact: true });
        await search.fill('no-such-piece');
        await search.press('Enter');
        await expect(page.getByText('No results found', { exact: true })).toBeVisible();
        await search.fill('');
        await search.press('Enter');
        await expect(page.getByText('Aurora solitaire ring', { exact: true }).filter({ visible: true })).toBeVisible();
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
      });

      test('sheet close stays beside the title; the whole panel scrolls', async ({ page }) => {
        await page.goto('/jewellery-inventory-item?id=JW-1001');
        await page.locator('.entity-detail__footer').getByRole('button', { name: 'Price breakdown' }).click();
        const sheet = page.locator('.sheet--open');
        const panel = sheet.locator('.sheet__panel');
        const header = sheet.locator('.sheet__header');
        const close = sheet.getByRole('button', { name: 'Close', exact: true });
        const title = sheet.locator('.sheet__title');
        await expect(close).toBeVisible();
        await sheet.evaluate(element => {
          element.querySelector('.sheet__title')!.textContent =
            'Price breakdown with a longer record title';
          element.querySelector('.sheet__description')!.textContent =
            'Supporting information must wrap without moving the close control below the title.';
        });
        const titleBox = (await title.boundingBox())!;
        const closeBox = (await close.boundingBox())!;
        expect(Math.abs(titleBox.y - closeBox.y)).toBeLessThanOrEqual(1);
        expect(titleBox.x + titleBox.width).toBeLessThanOrEqual(closeBox.x);
        expect(closeBox.width).toBeGreaterThanOrEqual(44);
        expect(await panel.evaluate(element => element.scrollWidth - element.clientWidth)).toBe(0);

        await sheet.locator('.sheet__content').evaluate(element => {
          for (let index = 0; index < 24; index++) {
            const paragraph = document.createElement('p');
            paragraph.textContent = `Additional record information ${index + 1}`;
            element.append(paragraph);
          }
        });
        await expect(sheet.getByRole('button', { name: 'Close breakdown' })).not.toBeInViewport();
        const headerTop = (await header.boundingBox())!.y;
        await panel.evaluate(element => element.scrollTo(0, 200));
        await expect.poll(async () => (await header.boundingBox())!.y).toBeLessThan(headerTop - 150);
        expect(await sheet.locator('.sheet__content').evaluate(element => element.scrollTop)).toBe(0);
        await panel.evaluate(element => element.scrollTo(0, element.scrollHeight));
        await expect(sheet.getByText('Additional record information 24', { exact: true })).toBeInViewport();
        await expect(sheet.getByRole('button', { name: 'Close breakdown' })).toBeInViewport();
        await expect(close).not.toBeInViewport();
        await panel.evaluate(element => element.scrollTo(0, 0));
        await close.click();
        await expect(sheet).toHaveCount(0);
      });

      test('page header and action footer scroll while tab navigation stays fixed', async ({ page }) => {
        await page.goto('/jewellery-inventory-item?id=JW-1001');
        const footer = page.locator('.entity-detail__footer');
        const header = page.locator('.entity-detail__header .material-header');
        const navigation = page.locator('.bottom-tab-bar');
        await expect(header).toBeVisible();
        await header.evaluate(element => element.classList.add('material-header--sticky'));
        const navTop = (await navigation.boundingBox())!.y;
        const headerTop = (await header.boundingBox())!.y;
        expect(await footer.evaluate(element => getComputedStyle(element).position)).toBe('static');
        await expect(footer).not.toBeInViewport();
        await footer.scrollIntoViewIfNeeded();
        await expect(footer.getByRole('button', { name: 'Price breakdown' })).toBeInViewport();
        expect((await header.boundingBox())!.y).toBeLessThan(headerTop);
        expect((await navigation.boundingBox())!.y).toBeCloseTo(navTop, 0);
        expect((await footer.boundingBox())!.y + (await footer.boundingBox())!.height).toBeLessThanOrEqual(navTop + 1);
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
      });
    });
  }
}

test('desktop sheet retains its separate body scroller', async ({ page }) => {
  await page.goto('/jewellery-inventory-item?id=JW-1001');
  await page.getByRole('button', { name: 'Price breakdown', exact: true }).click();
  const sheet = page.locator('.sheet--open');
  await expect(sheet).toBeVisible();
  expect(await sheet.locator('.sheet__content').evaluate(element => getComputedStyle(element).overflowY)).toBe('auto');
  expect(await sheet.locator('.sheet__panel').evaluate(element => getComputedStyle(element).overflowY)).toBe('hidden');
});
