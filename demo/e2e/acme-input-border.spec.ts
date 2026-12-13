import { expect, test } from '@playwright/test';

for (const scheme of ['light', 'dark']) {
  test(`Acme ${scheme} input boundaries remain visible`, async ({ page }) => {
    await page.addInitScript(scheme => {
      localStorage.setItem('vaadin-theme', scheme);
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: 'brand-aura-acme.css', p: {}, f: '',
      }));
    }, scheme);
    await page.goto('/entity-form-panel');
    const field = page.locator('vaadin-text-field').filter({
      has: page.getByRole('textbox', { name: 'department', exact: true }),
    }).first();
    await expect(field).toBeVisible();
    const border = () => field.evaluate(element =>
      getComputedStyle(element.shadowRoot!.querySelector('[part="input-field"]')!).borderColor);
    await expect.poll(border).not.toBe('rgba(0, 0, 0, 0)');
    const rest = await border();
    await field.hover();
    await expect.poll(border).not.toBe(rest);
    const hover = await border();
    await field.getByRole('textbox').focus();
    await expect.poll(border).not.toBe(hover);
  });
}
