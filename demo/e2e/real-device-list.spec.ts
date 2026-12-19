import { devices, expect, test } from '@playwright/test';

for (const device of ['iPhone 13', 'Pixel 7']) {
  test.describe(device, () => {
    const { defaultBrowserType, ...options } = devices[device];
    test.use(options);

    test('landscape phone keeps native feed styling', async ({ page }, testInfo) => {
      await page.setViewportSize({ width: 844, height: 390 });
      await page.goto('/drivers');
      await expect(page.locator('.entity-list--phone')).toBeVisible();
      const card = page.locator('.entity-list__feed .entity-media-card').first();
      await expect(card).toBeVisible();
      await expect(card.locator('.entity-media-card__metrics')).toHaveCSS('display', 'grid');
      const feed = await page.locator('.entity-list__feed').boundingBox();
      expect(feed!.height).toBeGreaterThan(0);
      expect(feed!.height).toBeLessThanOrEqual(390);
      await testInfo.attach('landscape-phone', {
        body: await page.screenshot(), contentType: 'image/png',
      });
    });

    for (const route of ['/drivers', '/quotations']) {
      test(`${route} starts and refreshes without recursive renderer wrapping`, async ({ page }, testInfo) => {
        const errors: string[] = [];
        let navigations = 0;
        page.on('pageerror', error => errors.push(error.message));
        page.on('request', request => {
          if (request.isNavigationRequest() && request.frame() === page.mainFrame()) navigations++;
        });
        await page.goto(route);
        const feed = page.locator('.entity-list__feed');
        const rows = feed.locator('.entity-list__row');
        await expect(rows.first()).toBeVisible();
        await expect.poll(() => feed.evaluate(element => {
          const renderer = (element as HTMLElement & {
            renderer?: { __virtualListConnectorPatched?: boolean; __rendererId?: string };
          }).renderer;
          return !!renderer?.__virtualListConnectorPatched && !!renderer.__rendererId;
        })).toBe(true);

        const chips = page.locator('.chip-group > *');
        await chips.nth(1).click();
        await expect(rows.first()).toBeVisible();
        await chips.first().click();
        await expect(rows.first()).toBeVisible();
        await page.waitForTimeout(1000);
        expect(errors).toEqual([]);
        expect(navigations).toBe(1);
        await testInfo.attach('phone-list', {
          body: await page.screenshot(), contentType: 'image/png',
        });
      });
    }
  });
}

for (const width of [810, 1024]) {
  test(`touch tablet at ${width}px keeps the desktop ListingBundle`, async ({ browser }, testInfo) => {
    const appearances: unknown[] = [];
    for (const hasTouch of [false, true]) {
      const context = await browser.newContext({
        ...devices['iPad (gen 7)'], viewport: { width, height: 1180 }, hasTouch,
        baseURL: testInfo.project.use.baseURL,
      });
      try {
        const page = await context.newPage();
        // A mouse-only Chromium context otherwise reports landscape regardless of the tablet viewport.
        await page.addInitScript(() => {
          Object.defineProperty(screen.orientation, 'type', { get: () => 'portrait-primary' });
        });
        await page.goto('/drivers');
        await expect(page.locator('vaadin-app-layout')).toHaveClass(/vm-tablet/);
        const grid = page.locator('.entity-list .listing-bundle-grid');
        await expect(grid.getByText('Name', { exact: true })).toBeVisible();
        await expect(grid.getByText('Elena Lindqvist', { exact: true })).toBeVisible();
        appearances.push(await grid.evaluate(element => {
          const style = getComputedStyle(element);
          const card = getComputedStyle(element.closest('.entity-list__card')!);
          const header = element.shadowRoot!.querySelector('[part~="header-cell"]')!;
          const cell = element.shadowRoot!.querySelector('[part~="body-cell"]')!;
          return {
            border: style.border, background: style.backgroundColor,
            cardDisplay: card.display, cardBorder: card.border,
            headerDisplay: getComputedStyle(header).display,
            cellPadding: getComputedStyle(cell).padding,
          };
        }));
        if (hasTouch) {
          await expect(page.locator('.bottom-tab-bar')).toBeVisible();
          await testInfo.attach('tablet-list', {
            body: await page.screenshot(), contentType: 'image/png',
          });
        }
      } finally {
        await context.close();
      }
    }
    expect(appearances[1]).toEqual(appearances[0]);
  });
}
