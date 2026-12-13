import { expect, test } from '@playwright/test';

const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';
const brands = ['acme', 'agentpay', 'enterprise', 'finexy', 'gradient', 'inter', 'lime', 'payvora',
  'premium-blue', 'tailadmin', 'velora'];

test.use({ viewport: { width: 390, height: 844 }, userAgent: ANDROID_UA, isMobile: true, hasTouch: true });

for (const brand of brands) {
  for (const scheme of ['light', 'dark', 'mixed']) {
    test(`${brand} ${scheme} phone search field stands out from the page`, async ({ page }, testInfo) => {
      await page.addInitScript(({ brand, scheme }) => {
        localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: `brand-aura-${brand}.css`, p: {}, f: '' }));
        localStorage.setItem('vaadin-theme', scheme);
      }, { brand, scheme });
      await page.goto('/crm-customers?as=admin');
      await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
      const search = page.locator('.entity-list .grid-toolbar__search');
      if (!(await search.isVisible())) {
        await page.locator('.entity-list .entity-list__search-toggle vaadin-button').click();
      }
      await expect(search).toBeVisible();

      const contrast = () => search.evaluate((field, base) => {
        const canvas = document.createElement('canvas');
        canvas.width = canvas.height = 1;
        const context = canvas.getContext('2d', { willReadFrequently: true })!;
        const paint = (colors: string[]) => {
          context.fillStyle = base;
          context.fillRect(0, 0, 1, 1);
          for (const color of colors) {
            context.fillStyle = color;
            context.fillRect(0, 0, 1, 1);
          }
          const [r, g, b] = Array.from(context.getImageData(0, 0, 1, 1).data).slice(0, 3)
            .map(value => value / 255)
            .map(value => value <= 0.03928 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4);
          return 0.2126 * r + 0.7152 * g + 0.0722 * b;
        };
        const layers: string[] = [];
        let node: Element | null = field.parentElement;
        while (node) {
          layers.unshift(getComputedStyle(node).backgroundColor);
          node = node.parentElement || ((node.getRootNode() as ShadowRoot).host ?? null);
        }
        const fill = getComputedStyle(field.shadowRoot!.querySelector('[part="input-field"]')!).backgroundColor;
        const page = paint(layers);
        const input = paint([...layers, fill]);
        return (Math.max(page, input) + 0.05) / (Math.min(page, input) + 0.05);
      }, scheme === 'dark' ? '#000' : '#fff');

      await expect.poll(contrast).toBeGreaterThanOrEqual(1.15);
      await page.screenshot({ path: testInfo.outputPath(`${brand}-${scheme}.png`) });
    });
  }
}
