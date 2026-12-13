import { expect, test, Page } from '@playwright/test';

const openPriceSheet = async (page: Page) => {
  await page.goto('/jewellery-inventory-item?id=JW-1001');
  await page.locator('.entity-detail__footer').getByRole('button', { name: 'Price breakdown' }).click();
  const sheet = page.locator('.sheet--open');
  await expect(sheet).toHaveCount(1);
  return sheet;
};

const panelColors = (sheet: ReturnType<Page['locator']>) => sheet.evaluate(el => {
  const probe = document.createElement('div');
  probe.style.colorScheme = 'light';
  probe.style.background = 'var(--native-surface)';
  el.appendChild(probe);
  const expected = getComputedStyle(probe).backgroundColor;
  probe.remove();
  return { actual: getComputedStyle(el.querySelector('.sheet__panel')!).backgroundColor, expected };
});

for (const width of [320, 390]) {
  test.describe(`sheet look ${width}`, () => {
    test.use({ viewport: { width, height: 844 }, isMobile: true, hasTouch: true });

    test('mixed scheme keeps the sheet surface on the light content palette', async ({ page }) => {
      await page.goto('/jewellery-inventory-item?id=JW-1001');
      await page.evaluate(() => {
        const root = document.documentElement;
        root.setAttribute('data-color-scheme', 'mixed');
        root.style.colorScheme = 'dark';
        root.style.setProperty('--aura-content-color-scheme', 'light');
      });
      await page.locator('.entity-detail__footer').getByRole('button', { name: 'Price breakdown' }).click();
      const sheet = page.locator('.sheet--open');
      await expect(sheet).toHaveCount(1);
      const { actual, expected } = await panelColors(sheet);
      expect(actual).toBe(expected);
    });

    test('swiping the handle down dismisses a bottom sheet, a short drag does not', async ({ page }) => {
      const sheet = await openPriceSheet(page);
      const handle = sheet.locator('.sheet__handle');
      const box = (await handle.boundingBox())!;
      const x = box.x + box.width / 2;
      const y = box.y + box.height / 2;
      await page.mouse.move(x, y);
      await page.mouse.down();
      await page.mouse.move(x, y + 20, { steps: 4 });
      await page.mouse.up();
      await expect(sheet).toHaveCount(1);
      await page.waitForTimeout(600);
      await page.mouse.move(x, y);
      await page.mouse.down();
      await page.mouse.move(x, y + 300, { steps: 8 });
      await page.mouse.up();
      await expect(page.locator('.sheet--open')).toHaveCount(0);
    });
  });
}
