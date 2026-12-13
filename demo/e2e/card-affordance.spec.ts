import { expect, test } from '@playwright/test';

const platforms = [
  { name: 'ios', userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Version/17.4 Mobile/15E148 Safari/604.1' },
  { name: 'android', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36' },
] as const;

for (const platform of platforms) {
  test.describe(`card affordance ${platform.name}`, () => {
    test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true,
      userAgent: platform.userAgent });

    for (const width of [320, 375, 390]) {
      test(`${width}: thumbnail and cover cards advertise navigation`, async ({ page }) => {
        test.setTimeout(120_000);
        await page.setViewportSize({ width, height: 844 });
        await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'light'));
        for (const route of ['/crm-customers', '/jewellery-collection', '/jewellery-inventory']) {
          await page.goto(route);
          const row = page.getByRole('link').filter({ has: page.locator('.entity-media-card') }).first();
          const card = row.locator('.entity-media-card');
          const cue = card.locator('.entity-media-card__open');
          await expect(cue).toBeVisible();
          await expect(cue).toHaveAttribute('aria-hidden', 'true');
          await expect(row).toHaveAttribute('tabindex', '0');
          await expect(row).toHaveCSS('cursor', 'pointer');
          await page.evaluate(() => document.fonts.ready);
          const geometry = await cue.evaluate(element => {
            const rect = element.getBoundingClientRect();
            const card = element.closest('.entity-media-card')!.getBoundingClientRect();
            return { right: rect.right, left: rect.left, cardRight: card.right, cardLeft: card.left };
          });
          expect(geometry.right).toBeLessThanOrEqual(geometry.cardRight);
          expect(geometry.left).toBeGreaterThan(geometry.cardLeft);
          expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
          const summary = page.getByRole('region', { name: 'Key metrics', exact: true });
          if (await summary.count()) {
            await expect(summary.locator('.entity-media-card__open')).toHaveCount(0);
            await expect(summary.getByRole('link')).toHaveCount(0);
            await expect(summary).not.toHaveAttribute('tabindex', '0');
          }
          const name = route.slice(1);
          await expect(page).toHaveScreenshot(`${name}-${platform.name}-${width}.png`,
            { animations: 'disabled', maxDiffPixelRatio: 0.01 });
          await card.evaluate(element => {
            const button = document.createElement('button');
            button.textContent = 'Nested action';
            element.append(button);
          });
          const nested = card.getByRole('button', { name: 'Nested action', exact: true });
          await nested.click();
          await nested.press('Enter');
          await expect(page).toHaveURL(new RegExp(`${route}$`));
          await nested.evaluate(element => element.remove());
          await row.focus();
          await expect(row).toBeFocused();
          await expect(row).toHaveCSS('outline-style', 'solid');
          await expect(row).toHaveCSS('outline-width', '2px');
          await row.press('Enter');
          await expect(page).toHaveURL(/(?:crm-customer-detail|jewellery-inventory-item)\?id=/);
          await page.goto(route);
          await expect(row).toBeVisible();
          await row.focus();
          await row.press('Space');
          await expect(page).toHaveURL(/(?:crm-customer-detail|jewellery-inventory-item)\?id=/);
        }
      });
    }

    for (const brand of ['acme', 'agentpay', 'enterprise', 'finexy', 'gradient', 'inter',
      'lime', 'payvora', 'premium-blue', 'tailadmin', 'velora']) {
      test(`${brand}: touch feedback and non-interactive summary`, async ({ page }) => {
        await page.addInitScript(brand => {
          localStorage.setItem('vaadin-theme', 'light');
          localStorage.setItem('vaadin-aura-theme', JSON.stringify({
            s: `brand-aura-${brand}.css`, p: {}, f: '',
          }));
        }, brand);
        await page.goto('/crm-customers');
        const row = page.getByRole('link').filter({ has: page.locator('.entity-media-card') }).first();
        const card = row.locator('.entity-media-card');
        await expect(card.locator('.entity-media-card__open')).toBeVisible();
        await expect(page.locator(`link[data-aura-preset="brand-aura-${brand}.css"]`))
          .toHaveAttribute('media', 'all');
        const rest = await card.evaluate(element => getComputedStyle(element).backgroundColor);
        const box = (await card.boundingBox())!;
        await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
        await page.mouse.down();
        await expect.poll(() => card.evaluate(element => getComputedStyle(element).backgroundColor)).not.toBe(rest);
        await expect(page).toHaveScreenshot(`pressed-${platform.name}-${brand}.png`,
          { animations: 'disabled', maxDiffPixelRatio: 0.01 });
        await page.mouse.up();
        await expect(page).toHaveURL(/crm-customer-detail\?id=/);
      });
    }
  });
}
