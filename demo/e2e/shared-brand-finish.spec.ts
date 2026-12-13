import { expect, test } from '@playwright/test';

for (const brand of ['payvora', 'finexy']) {
  test(`${brand} retains its finish with shared rules`, async ({ page }) => {
    await page.addInitScript(brand => {
      localStorage.setItem('vaadin-theme', 'light');
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: `brand-aura-${brand}.css`, p: {}, f: '',
      }));
    }, brand);
    await page.goto('/crm-customers?as=admin');
    const grid = page.locator('.entity-list__card vaadin-grid').first();
    await expect(grid).toBeVisible();
    await expect(grid).toHaveCSS('border-radius', '0px');

    await page.goto('/crm-customers-new?as=admin');
    const customer = page.getByRole('textbox', { name: 'Customer', exact: true });
    const field = page.locator('vaadin-text-field').filter({ has: customer });
    const border = () => field.evaluate(element =>
      getComputedStyle(element.shadowRoot!.querySelector('[part="input-field"]')!).borderColor);
    const rest = await border();
    await customer.click();
    const accent = await field.evaluate(element => {
      const sample = document.createElement('span');
      sample.style.border = '1px solid var(--brand-form-border-color)';
      element.shadowRoot!.append(sample);
      const color = getComputedStyle(sample).borderTopColor;
      sample.remove();
      return color;
    });
    expect(accent).not.toBe(rest);
    await expect.poll(border).toBe(accent);
    await customer.hover();
    await expect.poll(border).toBe(accent);
    await expect(page.locator('.fsc').first()).toHaveCSS('opacity', '1');
  });
}
