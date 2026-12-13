import { test, expect } from '@playwright/test';

// Lime's yellow-green accent (#c9f500 / #bce600 / #486000) must not leak into other brands.
for (const brand of ['mint', 'acme', 'agentpay', 'finexy', 'payvora', 'tailadmin']) {
  for (const scheme of ['light', 'dark']) {
    test(`${brand} (${scheme}) shows no lime colours`, async ({ page }) => {
      await page.addInitScript(([brand, scheme]) => {
        localStorage.setItem('vaadin-theme', scheme);
        localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: `brand-aura-${brand}.css`, p: {}, f: '' }));
      }, [brand, scheme]);
      await page.goto('/crm-customers?as=admin');
      await expect(page.locator('.entity-list vaadin-grid').first()).toBeVisible();
      await page.waitForTimeout(500);

      const leaks = await page.evaluate(() => {
        const limeLike = (c: string) => {
          const m = c.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/);
          if (!m) return false;
          const [r, g, b] = [+m[1], +m[2], +m[3]];
          return (Math.abs(r - 201) < 30 && g > 220 && b < 40) || (Math.abs(r - 72) < 12 && Math.abs(g - 96) < 12 && b < 12);
        };
        const props = ['color', 'backgroundColor', 'borderTopColor', 'outlineColor'] as const;
        const found = new Set<string>();
        const visit = (root: ParentNode) => root.querySelectorAll('*').forEach(el => {
          const style = getComputedStyle(el);
          for (const p of props) if (limeLike(style[p])) found.add(`${el.localName}.${(el.getAttribute('class') ?? '').split(' ')[0]} ${p}=${style[p]}`);
          if ((el as HTMLElement).shadowRoot) visit((el as HTMLElement).shadowRoot!);
        });
        visit(document);
        return [...found].slice(0, 20);
      });
      expect(leaks).toEqual([]);
    });
  }
}
