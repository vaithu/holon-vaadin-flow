import { expect, test } from '@playwright/test';

for (const scheme of ['light', 'dark']) {
  test(`Velora ${scheme} restores its headers after switching brands`, async ({ page }) => {
    await page.addInitScript(scheme => {
      localStorage.setItem('vaadin-theme', scheme);
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: 'brand-aura-velora.css', p: {}, f: '',
      }));
    }, scheme);
    await page.goto('/crm-customers?as=admin');
    await expect(page.getByRole('heading', { name: 'Customers', exact: true })).toBeVisible({ timeout: 45_000 });
    const navbar = () => page.locator('vaadin-app-layout').evaluate(element =>
      getComputedStyle(element.shadowRoot!.querySelector('[part~="navbar"]')!).backgroundColor);
    await expect.poll(navbar).toBe('rgb(36, 84, 97)');
    const open = async () => {
      await page.locator('vaadin-button')
        .filter({ has: page.locator('vaadin-icon[icon="vaadin:adjust"]') }).click();
      await page.getByRole('menuitem', { name: 'Appearance', exact: true }).click();
    };
    for (const brand of ['Lime', 'Payvora', 'Velora']) {
      await open();
      await page.getByRole('radio', { name: `${brand} Brand file`, exact: true }).click();
      await page.getByRole('button', { name: 'Apply', exact: true }).click();
      await expect.poll(() => page.evaluate(() =>
        JSON.parse(localStorage.getItem('vaadin-aura-theme')!).s))
        .toBe(`brand-aura-${brand.toLowerCase()}.css`);
    }
    await expect.poll(navbar).toBe('rgb(36, 84, 97)');
    await expect.poll(() => page.evaluate(() =>
      getComputedStyle(document.documentElement).getPropertyValue('--brand-navigation-surface').trim()))
      .toBe('');
    await expect(page.locator('.app-bar__search')).toBeVisible();
    await expect.poll(() => page.locator('.app-bar__search').evaluate(element =>
      getComputedStyle(element.shadowRoot!.querySelector('[part="input-field"]')!).color))
      .toBe('rgb(243, 251, 250)');
  });
}
