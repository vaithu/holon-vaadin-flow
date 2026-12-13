import { expect, test } from '@playwright/test';

const brands = ['acme', 'agentpay', 'enterprise', 'finexy', 'gradient', 'inter',
  'lime', 'payvora', 'premium-blue', 'tailadmin', 'velora'];
const platforms = [
  { name: 'ios', userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Version/17.4 Mobile/15E148 Safari/604.1' },
  { name: 'android', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36' },
] as const;

for (const platform of platforms) {
  test.describe(`shared form layout ${platform.name}`, () => {
    test.use({ viewport: { width: 1440, height: 1000 }, isMobile: true, hasTouch: true,
      userAgent: platform.userAgent });

    for (const brand of brands) {
      test(`${brand} preserves fields, readable guidance and scrolling actions`, async ({ page }) => {
        test.setTimeout(120_000);
        const errors: string[] = [];
        page.on('pageerror', error => errors.push(error.message));
        await page.addInitScript(brand => {
          localStorage.setItem('vaadin-theme', 'light');
          localStorage.setItem('vaadin-aura-theme', JSON.stringify({
            s: `brand-aura-${brand}.css`, p: {}, f: '',
          }));
        }, brand);
        await page.goto('/crm-customers-new');
        const customer = page.getByRole('textbox', { name: 'Customer', exact: true });
        await expect(customer).toBeVisible();
        await expect(page.locator(`link[data-aura-preset="brand-aura-${brand}.css"]`))
          .toHaveAttribute('media', 'all');
        const fieldShape = () => customer.evaluate(input => {
          const field = input.closest('vaadin-text-field')!;
          const style = getComputedStyle(field.shadowRoot!.querySelector('[part="input-field"]')!);
          return { radius: style.borderRadius, border: style.borderTopWidth, style: style.borderTopStyle };
        });
        const desktopShape = await fieldShape();

        for (const width of [320, 375, 390]) {
          await page.setViewportSize({ width, height: 844 });
          await page.reload();
          await expect(customer).toBeVisible();
          await page.evaluate(() => document.fonts.ready);
          await expect.poll(fieldShape).toEqual(desktopShape);
          expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
          const layout = await page.locator('.ecf').evaluate(form => {
            const body = form.querySelector('.d-body')!;
            const surface = body.getBoundingClientRect();
            const guidance = form.querySelector('.avp__sub')!;
            const style = getComputedStyle(guidance);
            return {
              left: surface.left, right: innerWidth - surface.right,
              steps: [...form.querySelectorAll('.fsc')].map(step => ({
                left: Math.round(step.getBoundingClientRect().left),
                height: step.getBoundingClientRect().height,
              })),
              guidanceHeight: guidance.getBoundingClientRect().height,
              guidanceLine: parseFloat(style.lineHeight),
              guidanceOverflow: guidance.scrollWidth - guidance.clientWidth,
              guidanceWrap: style.whiteSpace,
            };
          });
          expect(layout.left).toBe(16);
          expect(layout.right).toBe(16);
          expect(layout.steps.length).toBeGreaterThan(1);
          expect(layout.steps.every(step => step.left === 16 && step.height > 100)).toBe(true);
          expect(layout.guidanceWrap).toBe('normal');
          expect(layout.guidanceOverflow).toBe(0);
          expect(layout.guidanceHeight).toBeGreaterThan(layout.guidanceLine);
          await expect(page.getByRole('button', { name: 'Initials', exact: true })).toBeInViewport();
          await expect(page.getByRole('button', { name: 'Upload logo', exact: true })).toBeInViewport();
          await expect(page).toHaveScreenshot(`form-${platform.name}-${brand}-${width}.png`,
            { animations: 'disabled', maxDiffPixelRatio: 0.01 });

          const title = page.getByRole('heading', { name: 'New customer', exact: true });
          const titleTop = (await title.boundingBox())!.y;
          const navigationTop = (await page.locator('.bottom-tab-bar').boundingBox())!.y;
          const save = page.getByRole('button', { name: 'Save customer', exact: true });
          await save.scrollIntoViewIfNeeded();
          await expect(save).toBeInViewport();
          await expect(title).not.toBeInViewport();
          expect((await title.boundingBox())!.y).toBeLessThan(titleTop);
          expect(await page.locator('.ecf > .sab').evaluate(bar => getComputedStyle(bar).position)).toBe('static');
          expect((await save.boundingBox())!.y + (await save.boundingBox())!.height)
            .toBeLessThanOrEqual(navigationTop);
          expect(Math.abs((await page.locator('.bottom-tab-bar').boundingBox())!.y - navigationTop))
            .toBeLessThanOrEqual(1);
          await expect(page).toHaveScreenshot(`form-actions-${platform.name}-${brand}-${width}.png`,
            { animations: 'disabled', maxDiffPixelRatio: 0.01 });
          await save.click();
          await expect(customer).toHaveAttribute('aria-invalid', 'true');
          await expect(customer).toBeInViewport();
        }
        expect(errors).toEqual([]);
      });
    }
  });
}
