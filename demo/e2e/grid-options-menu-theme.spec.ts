import { expect, test } from '@playwright/test';

const brands = ['acme', 'agentpay', 'enterprise', 'finexy', 'gradient', 'inter', 'lime', 'payvora',
  'premium-blue', 'tailadmin', 'velora'];

for (const brand of brands) {
  for (const scheme of ['light', 'dark', 'mixed']) {
    test(`${brand} ${scheme} grid options menu is readable`, async ({ page }, testInfo) => {
      await page.addInitScript(({ brand, scheme }) => {
        localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: `brand-aura-${brand}.css`, p: {}, f: '' }));
        localStorage.setItem('vaadin-theme', scheme);
      }, { brand, scheme });
      await page.goto('/crm-customers?as=admin');
      await page.locator('.grid-toolbar vaadin-icon[icon="vaadin:cog"]:visible').first().click();
      const refresh = page.getByRole('menuitem', { name: 'Refresh' });
      await expect(refresh).toBeVisible();
      const contrast = (part: string) => refresh.evaluate((item, { base, part }) => {
        const text = item.querySelector(part)!;
        const overlay = item.closest('vaadin-context-menu')!.shadowRoot!
          .querySelector('vaadin-context-menu-overlay')!.shadowRoot!.querySelector('[part="overlay"]')!;
        const background = getComputedStyle(overlay).backgroundColor;
        const canvas = document.createElement('canvas');
        canvas.width = canvas.height = 1;
        const context = canvas.getContext('2d', { willReadFrequently: true })!;
        const luminance = (color: string, base = '#fff', alpha = 1) => {
          context.clearRect(0, 0, 1, 1);
          context.globalAlpha = 1;
          context.fillStyle = base;
          context.fillRect(0, 0, 1, 1);
          context.globalAlpha = alpha;
          context.fillStyle = color;
          context.fillRect(0, 0, 1, 1);
          const [r, g, b] = Array.from(context.getImageData(0, 0, 1, 1).data).slice(0, 3)
            .map(value => value / 255)
            .map(value => value <= 0.03928 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4);
          return 0.2126 * r + 0.7152 * g + 0.0722 * b;
        };
        const back = luminance(background, base);
        const fore = luminance(getComputedStyle(text).color, background, Number(getComputedStyle(text).opacity));
        return (Math.max(back, fore) + 0.05) / (Math.min(back, fore) + 0.05);
      }, { base: scheme === 'dark' ? '#000' : '#fff', part });
      await expect.poll(() => contrast('span')).toBeGreaterThanOrEqual(4.5);
      await expect.poll(() => contrast('vaadin-icon')).toBeGreaterThanOrEqual(3);
      await expect.poll(() => page.getByRole('menuitem').evaluateAll(items => items.every(item =>
        !!item.querySelector('vaadin-icon')?.shadowRoot?.querySelector('#svg-group > *')))).toBe(true);
      const ring = await page.getByRole('menuitem').first().evaluate((item, base) => {
        const overlay = item.closest('vaadin-context-menu')!.shadowRoot!
          .querySelector('vaadin-context-menu-overlay')!.shadowRoot!.querySelector('[part="overlay"]')!;
        const canvas = document.createElement('canvas');
        canvas.width = canvas.height = 1;
        const context = canvas.getContext('2d', { willReadFrequently: true })!;
        const luminance = (color: string, under: string) => {
          context.fillStyle = under;
          context.fillRect(0, 0, 1, 1);
          context.fillStyle = color;
          context.fillRect(0, 0, 1, 1);
          const [r, g, b] = Array.from(context.getImageData(0, 0, 1, 1).data).slice(0, 3)
            .map(value => value / 255)
            .map(value => value <= 0.03928 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4);
          return 0.2126 * r + 0.7152 * g + 0.0722 * b;
        };
        const background = getComputedStyle(overlay).backgroundColor;
        const back = luminance(background, base);
        const fore = luminance(getComputedStyle(item).outlineColor, background);
        return { style: getComputedStyle(item).outlineStyle, contrast: (Math.max(back, fore) + 0.05) / (Math.min(back, fore) + 0.05) };
      }, scheme === 'dark' ? '#000' : '#fff');
      if (ring.style !== 'none') expect(ring.contrast).toBeGreaterThanOrEqual(3);
      await page.screenshot({ path: testInfo.outputPath(`${brand}-${scheme}.png`), clip: await menuClip(page) });
    });
  }
}

async function menuClip(page: import('@playwright/test').Page) {
  const box = await page.getByRole('menu').last().boundingBox();
  if (!box) throw new Error('Options menu not visible');
  return { x: Math.max(0, box.x - 8), y: Math.max(0, box.y - 8), width: box.width + 16, height: box.height + 16 };
}
