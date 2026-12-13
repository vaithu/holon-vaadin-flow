import { expect, test } from '@playwright/test';

for (const brand of ['lime', 'agentpay', 'payvora', 'velora', 'acme', 'tailadmin']) {
  test(`${brand} gives the Print header action a themed outline`, async ({ page }) => {
    await page.addInitScript(brand => {
      localStorage.setItem('vaadin-theme', 'light');
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: `brand-aura-${brand}.css`, p: {}, f: '',
      }));
    }, brand);
    await page.goto('/crm-customer-detail?id=469');
    const print = page.getByRole('button', { name: 'Print', exact: true });
    await expect(print).toBeVisible();
    await expect(print).toHaveAttribute('theme', /tertiary/);
    await expect(print).toHaveCSS('border-top-width', '1px');
    await expect(print).toHaveCSS('border-top-style', 'solid');
    await expect(print).not.toHaveCSS('border-top-color', 'rgba(0, 0, 0, 0)');
    const shadow = await print.evaluate(element => getComputedStyle(element).boxShadow);
    if (['lime', 'agentpay', 'payvora'].includes(brand)) {
      expect(shadow).toBe('none');
    } else {
      expect(shadow).not.toBe('none');
    }
    await print.hover();
    await expect(print).not.toHaveCSS('border-top-color', 'rgba(0, 0, 0, 0)');
  });
}
