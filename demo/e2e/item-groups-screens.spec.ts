import { expect, test } from '@playwright/test';
import path from 'node:path';

const OUT = path.join('target', 'item-groups-shots');
const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';

test.describe('item groups desktop', () => {
  test.use({ viewport: { width: 1920, height: 1080 } });

  test('updates existing detail nodes and restores a previously empty listing', async ({ page }) => {
    await page.goto('/item-groups');
    await expect(page.getByText('PT-SEN-H1', { exact: true })).toBeVisible();
    await expect(page.getByText('9 SKUs', { exact: true })).toBeVisible();
    const activeSkus = page.getByRole('group', { name: 'Active SKUs', exact: true });
    await expect(activeSkus.locator('.hstrip__value')).toHaveText('9');
    await expect(page.locator('.item-groups-detail .hstrip__cell')).toHaveCount(5);
    await expect(page.getByRole('button', { name: '＋ Add group', exact: true })).toBeDisabled();
    const title = await page.getByText('Humidity sensors', { exact: true }).elementHandle();
    const sku = await page.getByText('PT-SEN-H1', { exact: true }).elementHandle();

    await page.screenshot({ path: path.join(OUT, 'desktop.png') });
    await page.getByText('Temperature', { exact: true }).click();
    await expect(page).toHaveURL(/id=SEN-TEMP/);
    await expect(page.getByText('Temperature sensors', { exact: true }).first()).toBeVisible();
    expect(await title!.evaluate(element => element.isConnected && element.textContent === 'Temperature sensors')).toBe(true);
    await expect(page.getByText('PT-SEN-H1', { exact: true })).not.toBeVisible();
    await expect(page.getByText('PrahaTech', { exact: true }).filter({ visible: true })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Pressure sensors · 7 SKUs', exact: true })).not.toBeVisible();
    await expect(page.getByText('12 SKUs', { exact: true })).toBeVisible();
    await expect(activeSkus.locator('.hstrip__value')).toHaveText('12');

    await page.getByText('Humidity', { exact: true }).click();
    await expect(page.getByText('PT-SEN-H1', { exact: true })).toBeVisible();
    await expect(activeSkus.locator('.hstrip__value')).toHaveText('9');
    await expect(page.getByRole('button', { name: 'Pressure sensors · 7 SKUs', exact: true })).toBeVisible();
    expect(await title!.evaluate(element => element.isConnected && element.textContent === 'Humidity sensors')).toBe(true);
    expect(await sku!.evaluate(element => element.isConnected)).toBe(true);

    await page.getByRole('tab', { name: 'Pricing', exact: true }).click();
    await expect(page.getByText('PLATINUM only', { exact: true }).last()).toBeVisible();
    await page.getByText('Temperature', { exact: true }).click();
    await expect(page.getByText('PLATINUM only', { exact: true })).not.toBeVisible();
    await page.getByText('Humidity', { exact: true }).click();
    await expect(page.getByText('PLATINUM only', { exact: true }).last()).toBeVisible();
    await page.getByRole('tab', { name: 'Items', exact: true }).click();
    await expect(page.getByText('PT-SEN-H1', { exact: true })).toBeVisible();
    const search = page.getByRole('toolbar', { name: 'Grid toolbar', exact: true }).first().getByRole('textbox');
    await search.fill('PT-SEN-H3');
    await search.press('Enter');
    await expect(page.getByText('PT-SEN-H1', { exact: true })).not.toBeVisible();
    await expect(page.getByText('PT-SEN-H3', { exact: true }).filter({ visible: true })).toHaveCount(1);
    await search.fill('');
    await search.press('Enter');
    await expect(page.getByText('PT-SEN-H1', { exact: true })).toBeVisible();

    await page.getByRole('button', { name: 'Raw', exact: true }).click();
    await expect(page.getByText('Cables & connectors', { exact: false }).first()).toBeVisible();
    await expect(page.getByText('Humidity', { exact: true })).not.toBeVisible();
    await expect(page).not.toHaveURL(/id=/);
    await page.getByRole('button', { name: 'All', exact: true }).click();
    await page.getByRole('button', { name: 'Sort', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Sort', exact: true })).toHaveAttribute('aria-pressed', 'true');
    await expect.poll(async () => {
      const bundles = await page.getByText('Bundles').filter({ visible: true }).boundingBox();
      const controllers = await page.getByText('Controllers').filter({ visible: true }).boundingBox();
      return bundles !== null && controllers !== null && bundles.y < controllers.y;
    }).toBe(true);
  });

  test('opens a child deep link and rejects an unknown group', async ({ page }) => {
    await page.goto('/item-groups?id=SEN-PRES');
    await expect(page.getByText('Pressure sensors', { exact: true }).first()).toBeVisible();
    await expect(page.getByText('Pressure', { exact: true })).toBeVisible();
    await page.goto('/item-groups?id=missing-group');
    await expect(page.getByText('No item group with id missing-group', { exact: false })).toBeVisible();
  });
});

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
]) {
  for (const width of [320, 375, 390]) {
    test.describe(`item groups ${platform.name} ${width}`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        deviceScaleFactor: 1,
        userAgent: platform.userAgent,
      });

      test('opens and returns from the shared detail', async ({ page }) => {
        await page.goto('/item-groups');
        await expect(page.getByRole('treegrid', { name: 'Item groups', exact: true })).toBeVisible();
        await expect(page.getByText('Humidity', { exact: true })).toBeVisible();
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: path.join(OUT, `${platform.name}-${width}-master.png`) });
        await page.getByText('Humidity', { exact: true }).click();
        await expect(page.getByText('Humidity sensors', { exact: true }).first()).toBeVisible();
        await expect(page.getByRole('group', { name: 'Active SKUs', exact: true })).toBeVisible();
        await expect(page.locator('.item-groups-detail .hstrip__cell')).toHaveCount(5);
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
        await page.screenshot({ path: path.join(OUT, `${platform.name}-${width}-detail.png`) });
        await page.getByRole('button', { name: 'Back', exact: true }).click();
        await expect(page.getByRole('treegrid', { name: 'Item groups', exact: true })).toBeVisible();
      });
    });
  }
}
