import { expect, test, type Page } from '@playwright/test';

const platforms = [
  { name: 'ios', userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Version/17.4 Mobile/15E148 Safari/604.1' },
  { name: 'android', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36' },
] as const;

async function settled(page: Page) {
  await expect(page.getByText('Outstanding receivables', { exact: true })).toBeVisible();
  await expect(page.locator('.responsive-stat-row')).toHaveCount(0);
  await expect(page.locator('.entity-media-card').first()).toBeVisible();
  await page.evaluate(() => document.fonts.ready);
  expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
  await expect(page.getByText('Internal error', { exact: true })).toHaveCount(0);
}

for (const platform of platforms) {
  for (const width of [320, 375, 390]) {
    test.describe(`customer composition ${platform.name} ${width}`, () => {
      test.use({ viewport: { width, height: 844 }, isMobile: true, hasTouch: true, userAgent: platform.userAgent });

      test('summary, avatar cards, risk, search, sorting and detail', async ({ page }) => {
        await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'light'));
        const errors: string[] = [];
        page.on('pageerror', error => errors.push(error.message));
        await page.goto('/crm-customers');
        await settled(page);
        const feed = page.locator('.entity-list__feed');
        const firstCard = page.locator('.entity-media-card').first();
        await expect(firstCard.locator('vaadin-avatar')).toHaveAttribute('abbr', 'AC');
        await expect(firstCard.getByText(/outstanding$/)).toBeVisible();
        const summaryValues = page.getByRole('region', { name: 'Key metrics', exact: true })
          .locator('.hstrip__value');
        for (const value of await summaryValues.all()) {
          expect(await value.evaluate(element => element.getBoundingClientRect().height /
            parseFloat(getComputedStyle(element).lineHeight))).toBeLessThan(1.1);
        }
        await expect(page.getByRole('button', { name: 'All', exact: true })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Active', exact: true })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Overdue', exact: true })).toBeVisible();
        await expect(page.getByRole('button', { name: 'Churn-risk', exact: true })).toBeVisible();
        await expect(page).toHaveScreenshot(`customers-${platform.name}-${width}.png`, { animations: 'disabled', maxDiffPixels: 100 });

        const navTop = (await page.locator('.bottom-tab-bar').boundingBox())!.y;
        await feed.hover();
        await page.mouse.wheel(0, 650);
        await expect(page.getByText('Outstanding receivables', { exact: true })).not.toBeInViewport();
        expect((await page.locator('.bottom-tab-bar').boundingBox())!.y).toBeCloseTo(navTop, 0);
        await feed.evaluate(element => element.scrollTop = 0);
        await page.getByRole('button', { name: 'Overdue', exact: true }).click();
        await expect(firstCard.getByText(/d overdue$/)).toBeVisible();
        await expect(firstCard.locator('.entity-media-card__value--error')).toBeVisible();
        await expect(page).toHaveScreenshot(`customers-overdue-${platform.name}-${width}.png`, { animations: 'disabled', maxDiffPixels: 100 });

        const search = page.getByRole('textbox', { name: 'Search', exact: true });
        await search.fill('no-such-customer-zzzz');
        await search.press('Enter');
        await expect(page.getByText('No results found', { exact: true })).toBeVisible();
        await search.fill('');
        await search.press('Enter');
        await expect(firstCard).toBeVisible();
        await page.getByRole('button', { name: 'All', exact: true }).click();
        await page.getByRole('button', { name: 'Sort records', exact: true }).click();
        await page.getByRole('menuitem', { name: 'Outstanding: high to low', exact: true }).click();
        await expect(page.getByRole('button', { name: 'Sort records', exact: true })).toContainText('Outstanding: high to low');
        await expect(firstCard.getByText('€42,600 outstanding', { exact: true })).toBeVisible();
        await firstCard.click();
        await expect(page).toHaveURL(/crm-customer-detail\?id=/);
        await expect(page.locator('.entity-detail .hstrip--summary')).toBeVisible();
        const metrics = page.getByRole('region', { name: 'Key metrics', exact: true });
        const headline = await metrics.getByText('Outstanding', { exact: true }).boundingBox();
        const supporting = await metrics.getByText('Open orders', { exact: true }).boundingBox();
        expect(supporting!.y).toBeGreaterThan(headline!.y + 40);
        await expect(page.locator('.entity-detail .material-header vaadin-avatar')).toBeVisible();
        await page.evaluate(() => document.fonts.ready);
        await expect(page).toHaveScreenshot(`customer-detail-${platform.name}-${width}.png`, { animations: 'disabled', maxDiffPixels: 100 });
        await page.locator('.entity-detail__back').click();
        await expect(page).toHaveURL(/\/crm-customers$/);
        await expect(page.locator('.entity-last-opened')).toHaveCount(1);
        expect(errors).toEqual([]);
      });

    });
  }
}

test('desktop keeps sortable columns, selection, summary and split detail', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto('/crm-customers?as=admin');
  const stats = page.locator('.responsive-stat-row');
  await expect(stats).toBeVisible();
  for (const label of ['Total customers', '★ T1 strategic', 'Open AR balance', 'ARR', 'Churn risk']) {
    await expect(stats.getByText(label, { exact: true })).toBeVisible();
  }
  await expect(stats.getByText('10000', { exact: true })).toBeVisible();
  await expect(stats.getByText('€24.65M', { exact: true })).toBeVisible();
  await expect(stats.getByText('€558.83M', { exact: true })).toBeVisible();
  await expect(page.locator('.hstrip--summary')).toHaveCount(0);
  await expect(page.getByRole('gridcell', { name: 'Acme Capital 00156', exact: false })).toBeVisible();
  await expect(page.locator('.entity-media-card')).toHaveCount(0);
  await expect(page.locator('vaadin-grid-sorter').filter({ hasText: 'ARR' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'New customer', exact: true })).toBeVisible();
  await page.evaluate(() => document.fonts.ready);
  await expect(page).toHaveScreenshot('customers-desktop.png', {
    animations: 'disabled', maxDiffPixelRatio: 0.01, mask: [page.locator('.crm-muted')],
  });
});

test('desktop customer detail keeps all hero metrics in one compact row', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 1000 });
    await page.goto('/crm-customer-detail?id=157');
    const metrics = page.getByRole('region', { name: 'Key metrics', exact: true });
    await expect(metrics).toBeVisible();
    await page.evaluate(() => document.fonts.ready);
    const first = (await metrics.getByText('Outstanding', { exact: true }).boundingBox())!;
    for (const label of ['Open orders', 'ARR', 'Contacts']) {
      const bounds = (await metrics.getByText(label, { exact: true }).boundingBox())!;
      expect(bounds.y).toBeCloseTo(first.y, 0);
      expect(bounds.x).toBeGreaterThan(first.x);
    }
    expect((await metrics.boundingBox())!.height).toBeLessThanOrEqual(110);
    await expect(page).toHaveScreenshot('customer-detail-desktop.png', {
      animations: 'disabled', maxDiffPixelRatio: 0.01,
  });
});
