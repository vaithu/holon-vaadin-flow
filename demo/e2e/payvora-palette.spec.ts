import { expect, test } from '@playwright/test';

for (const scheme of ['light', 'dark']) {
  test(`Payvora ${scheme} keeps teal accents and soft-green actions`, async ({ page }) => {
    await page.addInitScript(scheme => {
      localStorage.setItem('vaadin-theme', scheme);
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: 'brand-aura-payvora.css', p: {}, f: '',
      }));
    }, scheme);
    await page.goto('/payvora-payments');
    await expect(page.getByRole('heading', { name: 'Payments', exact: true }).first()).toBeVisible();
    await expect(page.locator('.app-page')).toHaveCSS('background-color',
      scheme === 'light' ? 'rgb(248, 249, 249)' : 'rgb(20, 20, 20)');
    const metric = page.locator('.highlight').first();
    await expect(metric).toHaveCSS('border-radius', '24px');
    await expect(metric).toHaveCSS('border-top-width', '1px');
    await expect(metric).toHaveCSS('padding', '11px 14px');
    await expect(metric.locator('.highlight__value')).toHaveCSS('font-weight', '400');
    await expect(metric.locator('.highlight__value')).toHaveCSS('font-size', '32px');
    expect(await metric.locator('.highlight__value').evaluate(element =>
      element.scrollWidth <= element.clientWidth)).toBe(true);
    await expect(metric.locator('.highlight__heading')).toHaveCSS('text-transform', 'none');
    const exportButton = page.getByRole('button', { name: 'Export', exact: true });
    await expect(exportButton).toHaveCSS('background-color', 'rgb(154, 217, 102)');
    await expect(exportButton).toHaveCSS('color', 'rgb(20, 40, 12)');
    const table = page.locator('.iyen-panel vaadin-grid').first();
    await expect(table).toHaveCSS('border-radius', '0px');
    await expect(table).toHaveCSS('border-top-width', '0px');
    await page.goto('/crm-customers?as=admin');
    const cards = page.locator('.highlight');
    await expect(cards).toHaveCount(5);
    await expect.poll(() => cards.evaluateAll(elements =>
      Math.max(...elements.map(element => element.getBoundingClientRect().height)))).toBeLessThan(130);
    await expect(cards.first()).toHaveCSS('padding', '11px 14px');
    await expect(cards.first().locator('.highlight__body')).toHaveCSS('display', 'flex');
    await expect(cards.nth(1).locator('.highlight__body')).toHaveCSS('align-content', 'start');
  });
}
