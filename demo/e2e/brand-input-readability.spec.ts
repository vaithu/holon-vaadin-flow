import { expect, test } from '@playwright/test';

const brands = ['acme', 'agentpay', 'enterprise', 'finexy', 'gradient', 'inter',
  'lime', 'payvora', 'premium-blue', 'tailadmin', 'velora'];

for (const brand of brands) {
  for (const scheme of ['light', 'dark']) {
    test(`${brand} ${scheme} form boundaries and states`, async ({ page }, testInfo) => {
      await page.addInitScript(({ brand, scheme }) => {
        localStorage.setItem('vaadin-theme', scheme);
        localStorage.setItem('vaadin-aura-theme', JSON.stringify({
          s: `brand-aura-${brand}.css`, p: {}, f: '',
        }));
      }, { brand, scheme });
      await page.goto('/entity-form-panel');
      const field = page.locator('vaadin-text-field').filter({
        has: page.getByRole('textbox', { name: 'department', exact: true }),
      }).first();
      await expect(field).toBeVisible();
      const measure = () => field.evaluate(element => {
        const part = element.shadowRoot!.querySelector('[part="input-field"]')!;
        const style = getComputedStyle(part);
        const canvas = document.createElement('canvas');
        const context = canvas.getContext('2d')!;
        const luminance = (color: string) => {
          context.clearRect(0, 0, 1, 1);
          context.fillStyle = style.backgroundColor;
          context.fillRect(0, 0, 1, 1);
          context.fillStyle = color;
          context.fillRect(0, 0, 1, 1);
          const rgb = [...context.getImageData(0, 0, 1, 1).data].slice(0, 3).map(v => {
            const s = v / 255;
            return s <= 0.04045 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4;
          });
          return rgb[0] * 0.2126 + rgb[1] * 0.7152 + rgb[2] * 0.0722;
        };
        const a = luminance(style.borderColor), b = luminance(style.backgroundColor);
        return {
          border: style.borderColor,
          width: style.borderTopWidth,
          contrast: (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05),
        };
      });
      await expect.poll(async () => (await measure()).contrast).toBeGreaterThanOrEqual(3);
      const rest = await measure();
      expect(rest.width).toBe('1px');
      await page.locator('.entity-form-panel').first().screenshot({
        path: testInfo.outputPath(`${brand}-${scheme}.png`),
      });
      await field.hover();
      await expect.poll(async () => (await measure()).border).not.toBe(rest.border);
      await expect.poll(async () => (await measure()).contrast).toBeGreaterThanOrEqual(3);
      await field.getByRole('textbox').focus();
      await expect.poll(async () => (await measure()).border).not.toBe(rest.border);
      await expect.poll(async () => (await measure()).contrast).toBeGreaterThanOrEqual(3);
      const focused = await measure();
      await field.screenshot({ path: testInfo.outputPath(`${brand}-${scheme}-focused.png`) });
      await field.evaluate(element => element.setAttribute('invalid', ''));
      await expect.poll(async () => (await measure()).border).not.toBe(focused.border);
      await expect.poll(async () => (await measure()).contrast).toBeGreaterThanOrEqual(3);
      await field.screenshot({ path: testInfo.outputPath(`${brand}-${scheme}-invalid.png`) });
      await field.evaluate(element => {
        element.removeAttribute('invalid');
        element.setAttribute('readonly', '');
      });
      await expect.poll(async () => (await measure()).border).toBe(rest.border);
      await field.evaluate(element => {
        element.removeAttribute('readonly');
        element.setAttribute('disabled', '');
      });
      await expect.poll(async () => (await measure()).border).toBe(rest.border);
      await field.evaluate(element => element.removeAttribute('invalid'));
    });
  }
}
