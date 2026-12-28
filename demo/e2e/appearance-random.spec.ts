import { expect, test } from '@playwright/test';

for (const scheme of ['light', 'dark', 'mixed']) {
  test(`Random ${scheme} applies its swatch accent instead of Lime`, async ({ page }) => {
    await page.addInitScript(scheme => {
      if (!sessionStorage.getItem('random-test-initialized')) {
        localStorage.setItem('vaadin-theme', scheme);
        localStorage.removeItem('vaadin-aura-theme');
        sessionStorage.setItem('random-test-initialized', 'true');
      }
    }, scheme);
    await page.goto('/crm-customers?as=admin');
    const button = page.getByRole('button', { name: 'New customer', exact: true });
    await expect(button).toBeVisible();
    const original = await button.evaluate(element => getComputedStyle(element).backgroundColor);
    await page.locator('vaadin-button')
      .filter({ has: page.locator('vaadin-icon[src$="/lucide/palette.svg"]') }).click();
    await page.getByRole('menuitem', { name: 'Appearance', exact: true }).click();
    const card = page.locator('.appearance-picker .apr__cards').nth(1).getByRole('radio').first();
    const swatch = await card.locator('.apr__swatch').evaluate(element => {
      const gradient = element.style.background;
      const colors = gradient.match(/oklch\([^)]*\)/g);
      if (!colors || colors.length !== 4) throw new Error('Random swatch must contain light and dark colors');
      return colors;
    });
    await card.click();
    await expect(button).toHaveCSS('background-color', original);
    await page.getByRole('button', { name: 'Apply', exact: true }).click();
    await expect(page.locator('.appearance-picker')).not.toBeVisible();
    const expected = await button.evaluate((element, color) => {
      const probe = document.createElement('span');
      probe.style.backgroundColor = color;
      element.appendChild(probe);
      const value = getComputedStyle(probe).backgroundColor;
      probe.remove();
      return value;
    }, swatch[scheme === 'dark' ? 1 : 0]);
    await expect(button).toHaveCSS('background-color', expected);
    expect(expected).not.toBe(original);
    const stored = await page.evaluate(() => JSON.parse(localStorage.getItem('vaadin-aura-theme')!));
    const storedColor = await page.evaluate(color => {
      const probe = document.createElement('span');
      probe.style.backgroundColor = color;
      document.body.appendChild(probe);
      const value = getComputedStyle(probe).backgroundColor;
      probe.remove();
      return value;
    }, stored.p['--aura-accent-color-light']);
    expect(storedColor).toBe(swatch[0]);
    await page.reload();
    await expect(button).toHaveCSS('background-color', expected);
  });
}
