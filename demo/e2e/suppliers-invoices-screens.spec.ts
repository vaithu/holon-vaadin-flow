import { expect, test } from '@playwright/test';

/**
 * Suppliers and Invoices (list, detail, new form) on iOS, Android and desktop. Screenshots go to
 * target/supplier-invoice-shots; the assertions are the layout guarantees of the other native-look specs: no
 * horizontal scroll, rows present. The desktop tests also save a supplier and pay an invoice.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const OUT = 'target/supplier-invoice-shots';

const ENTITIES = [
  { name: 'suppliers', list: '/suppliers', form: '/suppliers-new', detail: '/supplier-detail', sample: 'S-0003', marker: 'Company' },
  { name: 'invoices', list: '/invoices', form: '/invoices-new', detail: '/invoice-detail', sample: 'INV-2026-0114', marker: 'Dates' },
] as const;

async function noOverflow(page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}

for (const entity of ENTITIES) {
  for (const platform of [
    { name: 'ios', userAgent: IOS_UA },
    { name: 'android', userAgent: ANDROID_UA },
  ] as const) {
    for (const width of [320, 390]) {
      test.describe(`${entity.name} ${platform.name} ${width}`, () => {
        test.use({
          viewport: { width, height: 844 },
          isMobile: true,
          hasTouch: true,
          deviceScaleFactor: 2,
          userAgent: platform.userAgent,
        });

        test('list, detail, new form', async ({ page }) => {
          const shot = (n: string) => page.screenshot({ path: `${OUT}/${entity.name}-${platform.name}-${width}-${n}.png` });
          await page.goto(entity.list, { waitUntil: 'domcontentloaded' });
          await expect(page.locator('.entity-list .mli').first()).toBeVisible({ timeout: 60_000 });
          await page.waitForTimeout(600);
          await noOverflow(page);
          await shot('1-list');

          await page.locator('.entity-list .mli').first().click();
          await expect(page.locator('.entity-detail')).toBeVisible({ timeout: 30_000 });
          await page.waitForTimeout(600);
          await noOverflow(page);
          await shot('2-detail');

          await page.goto(entity.form, { waitUntil: 'domcontentloaded' });
          await expect(page.locator('.ecf')).toBeVisible({ timeout: 30_000 });
          await page.waitForTimeout(600);
          await noOverflow(page);
          await shot('3-new');
        });
      });
    }
  }

  test.describe(`${entity.name} desktop`, () => {
    test.use({ viewport: { width: 1440, height: 900 } });

    test('list, detail, new form', async ({ page }) => {
      const shot = (n: string) => page.screenshot({ path: `${OUT}/${entity.name}-desktop-${n}.png` });
      await page.goto(entity.list, { waitUntil: 'domcontentloaded' });
      await expect(page.getByText(entity.sample).first()).toBeVisible({ timeout: 60_000 });
      await page.waitForTimeout(600);
      await shot('1-list');
      await page.goto(entity.detail, { waitUntil: 'domcontentloaded' });
      await expect(page.getByText(entity.marker, { exact: true }).first()).toBeVisible({ timeout: 30_000 });
      await page.waitForTimeout(600);
      await shot('2-detail');
      await page.goto(entity.form, { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.ecf')).toBeVisible({ timeout: 30_000 });
      await page.waitForTimeout(600);
      await shot('3-new');
    });
  });
}

test.describe('suppliers and invoices: writes', () => {
  test.use({ viewport: { width: 1440, height: 900 } });

  test('a new supplier is saved and found in the list', async ({ page }) => {
    const name = `Zz Test Supplier ${Date.now()}`;
    await page.goto('/suppliers', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('S-0003').first()).toBeVisible({ timeout: 60_000 });
    await page.goto('/suppliers-new', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('.ecf')).toBeVisible({ timeout: 30_000 });
    await page.getByLabel('Name').first().fill(name);
    await page.getByLabel('City').first().fill('Oslo');
    await page.getByRole('button', { name: 'Save supplier' }).first().click();
    await page.waitForURL(/\/suppliers$/, { timeout: 15_000 });
    const search = page.locator('input[placeholder*="Search by name"]').first();
    await search.fill(name);
    await search.press('Enter');
    await expect(page.getByText(name).first()).toBeVisible({ timeout: 15_000 });
  });

  test('an open invoice can be marked as paid', async ({ page }) => {
    await page.goto('/invoice-detail', { waitUntil: 'domcontentloaded' });
    await expect(page.getByText('Brenner Elektronik GmbH').first()).toBeVisible({ timeout: 60_000 });
    await page.locator('.mli', { hasText: 'INV-2026-0113' }).first().click();
    await page.waitForURL(/id=2/, { timeout: 15_000 });
    await page.getByRole('button', { name: 'Mark paid' }).first().waitFor({ state: 'visible', timeout: 15_000 });
    await page.getByRole('button', { name: 'Mark paid' }).first().click();
    await page.waitForTimeout(800);
    await page.goto('/invoices', { waitUntil: 'domcontentloaded' });
    const search = page.locator('input[placeholder*="Search by invoice"]').first();
    await search.fill('INV-2026-0113');
    await search.press('Enter');
    await expect(page.locator('.crm-pill', { hasText: 'Paid' }).first()).toBeVisible({ timeout: 15_000 });
  });
});
