import { expect, test, type Locator, type Page } from '@playwright/test';

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const OUT = 'target/balance-sheet-shots';

async function noOverflow(page: Page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}

async function footerValues(grid: Locator) {
  return grid.locator('[part~="listing-summary"]').evaluateAll(cells => cells.map(cell =>
    cell.querySelector('slot')?.assignedNodes().map(node => node.textContent).join('') ?? ''));
}

async function assertStatementStructure(page: Page) {
  const assets = page.locator('vaadin-grid').nth(0);
  const liabilities = page.locator('vaadin-grid').nth(1);
  await expect.poll(() => assets.evaluate((grid: HTMLElement & { size: number }) => grid.size)).toBe(10);
  await expect.poll(() => liabilities.evaluate((grid: HTMLElement & { size: number }) => grid.size)).toBe(17);
  await expect(assets.locator('[part~="listing-section"]').first()).toHaveCSS('font-weight', '700');
  await expect(assets.locator('[part~="listing-subtotal"]').first()).toHaveCSS('font-weight', '600');
  for (const [part, token] of [
    ['listing-section', '--brand-text'],
    ['listing-subtotal', '--warn-text'],
    ['listing-summary', '--ok-dark'],
  ]) {
    const expectedColor = await assets.evaluate((grid, colorToken) => {
      const sample = document.createElement('span');
      sample.style.color = `color-mix(in srgb, var(${colorToken}) 85%, var(--text-primary))`;
      grid.shadowRoot!.append(sample);
      const color = getComputedStyle(sample).color;
      sample.remove();
      return color;
    }, token);
    await expect(assets.locator(`[part~="${part}"]`).first()).toHaveCSS('color', expectedColor);
  }
  await expect.poll(() => footerValues(assets))
    .toEqual(['', 'TOTAL ASSETS', '€5,839,800', '€5,508,000', '+€331,800']);
  await expect.poll(() => footerValues(liabilities))
    .toEqual(['', 'TOTAL LIAB + EQUITY', '€(5,839,800)', '€(5,508,000)', '+€(331,800)']);
  await expect(assets.getByText('TOTAL ASSETS', { exact: true })).toHaveCount(1);
  return { assets, liabilities };
}

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  for (const width of [320, 375, 390]) {
    test.describe(`balance sheet ${platform.name} ${width}`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        deviceScaleFactor: 2,
        userAgent: platform.userAgent,
      });

      test('renders report and flags sample mismatch', async ({ page }) => {
        await page.goto('/balance-sheet', { waitUntil: 'domcontentloaded' });
        await expect(page.getByRole('heading', { name: 'Balance Sheet' })).toBeVisible();
        await expect(page.getByText('Sample figures do not reconcile')).toBeVisible();
        await expect(page.getByText('Cash & cash equivalents')).toBeVisible();
        await expect(page.getByText('TOTAL ASSETS', { exact: true })).toBeVisible();
        await expect(page.getByText('Current ratio')).toBeVisible();
        await expect(page.getByRole('button', { name: 'Export' })).toBeDisabled();
        const { assets, liabilities } = await assertStatementStructure(page);
        await noOverflow(page);
        await page.getByRole('heading', { name: 'Balance Sheet' }).scrollIntoViewIfNeeded();
        await page.screenshot({ path: `${OUT}/${platform.name}-${width}.png` });
        await assets.scrollIntoViewIfNeeded();
        await assets.screenshot({ path: `${OUT}/${platform.name}-${width}-assets.png` });
        await assets.evaluate((grid: HTMLElement & { scrollToIndex: (index: number) => void }) => {
          grid.scrollToIndex(6);
          const table = grid.shadowRoot!.querySelector('#table')!;
          table.scrollLeft = table.scrollWidth;
        });
        await expect(assets.getByText('Total non-current', { exact: true })).toBeVisible();
        await assets.screenshot({ path: `${OUT}/${platform.name}-${width}-assets-totals.png` });
        await liabilities.scrollIntoViewIfNeeded();
        await liabilities.evaluate((grid: HTMLElement & { scrollToIndex: (index: number) => void }) =>
          grid.scrollToIndex(12));
        await expect(liabilities.locator('[part~="listing-total"]').first()).toHaveCSS('font-weight', '700');
        await liabilities.screenshot({ path: `${OUT}/${platform.name}-${width}-liabilities.png` });
        await noOverflow(page);
      });
    });
  }
}

test.describe('balance sheet desktop', () => {
  test.use({ viewport: { width: 1440, height: 1000 } });

  test('renders three service-backed listings and searchable accounts', async ({ page }) => {
    await page.goto('/balance-sheet', { waitUntil: 'domcontentloaded' });
    await expect(page.getByRole('heading', { name: 'Balance Sheet' })).toBeVisible();
    await expect(page.locator('vaadin-grid')).toHaveCount(3);
    await expect(page.getByText('TOTAL ASSETS', { exact: true })).toBeVisible();
    await expect(page.getByText('Cash conversion cycle')).toBeVisible();
    const { assets, liabilities } = await assertStatementStructure(page);
    await page.screenshot({ path: `${OUT}/desktop.png` });
    await assets.scrollIntoViewIfNeeded();
    await assets.screenshot({ path: `${OUT}/desktop-assets.png` });
    await liabilities.evaluate((grid: HTMLElement & { scrollToIndex: (index: number) => void }) =>
      grid.scrollToIndex(12));
    await expect(liabilities.locator('[part~="listing-total"]').first()).toHaveCSS('font-weight', '700');
    await liabilities.screenshot({ path: `${OUT}/desktop-liabilities.png` });

    const liabilitiesSearch = page.locator('.listing-bundle').nth(1)
      .locator('input[placeholder="Search accounts"]');
    await liabilitiesSearch.fill('no-matching-account');
    await liabilitiesSearch.press('Enter');
    await expect.poll(() => liabilities.evaluate((grid: HTMLElement & { size: number }) => grid.size)).toBe(0);
    await expect.poll(() => footerValues(liabilities))
      .toEqual(['', 'TOTAL LIAB + EQUITY', '€(5,839,800)', '€(5,508,000)', '+€(331,800)']);
    await liabilitiesSearch.fill('Accounts payable');
    await liabilitiesSearch.press('Enter');
    await expect(liabilities.getByRole('row', { name: /2000 Accounts payable/ })).toHaveCount(1);
    await expect(liabilities.getByText('Accounts payable', { exact: true })).toBeVisible();
    await expect.poll(() => footerValues(liabilities))
      .toEqual(['', 'TOTAL LIAB + EQUITY', '€(5,839,800)', '€(5,508,000)', '+€(331,800)']);
    await noOverflow(page);
  });
});

test.describe('report accent readability', () => {
  test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, userAgent: IOS_UA });

  for (const brand of ['acme', 'agentpay', 'enterprise', 'finexy', 'gradient', 'inter',
    'lime', 'payvora', 'premium-blue', 'tailadmin', 'velora']) {
    test(`${brand} uses readable semantic text`, async ({ page }) => {
      await page.addInitScript(brand => {
        localStorage.setItem('vaadin-theme', 'light');
        localStorage.setItem('vaadin-aura-theme', JSON.stringify({
          s: `brand-aura-${brand}.css`, p: {}, f: '',
        }));
      }, brand);
      await page.goto('/balance-sheet');
      const assets = page.locator('vaadin-grid').first();
      await expect(assets.getByText('TOTAL ASSETS', { exact: true })).toBeVisible();
      for (const part of ['listing-section', 'listing-subtotal', 'listing-summary']) {
        const cell = assets.locator(`[part~="${part}"]`).first();
        await expect.poll(() => cell.evaluate(element => {
          const style = getComputedStyle(element);
          const canvas = document.createElement('canvas');
          const context = canvas.getContext('2d')!;
          const luminance = (foreground: boolean) => {
            context.clearRect(0, 0, 1, 1);
            context.fillStyle = style.backgroundColor;
            context.fillRect(0, 0, 1, 1);
            if (foreground) {
              context.fillStyle = style.color;
              context.fillRect(0, 0, 1, 1);
            }
            const rgb = [...context.getImageData(0, 0, 1, 1).data].slice(0, 3).map(value => {
              const s = value / 255;
              return s <= 0.04045 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4;
            });
            return rgb[0] * 0.2126 + rgb[1] * 0.7152 + rgb[2] * 0.0722;
          };
          const text = luminance(true), background = luminance(false);
          return (Math.max(text, background) + 0.05) / (Math.min(text, background) + 0.05);
        }), { message: `${brand}: ${part} text contrast` }).toBeGreaterThanOrEqual(4.5);
      }
      await assets.scrollIntoViewIfNeeded();
      await expect(assets).toHaveScreenshot(`report-${brand}.png`,
        { animations: 'disabled', maxDiffPixelRatio: 0.01 });
    });
  }
});
