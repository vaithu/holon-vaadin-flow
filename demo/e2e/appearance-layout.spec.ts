import { expect, test } from '@playwright/test';

test('Appearance keeps its card grid after assignment picker styles load', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('vaadin-theme', 'light');
    localStorage.setItem('vaadin-aura-theme', JSON.stringify({
      s: 'brand-aura-lime.css', p: {}, f: '',
    }));
  });
  await page.goto('/new-customer-crm');
  await expect(page.locator('.ecf')).toBeVisible();
  await page.locator('vaadin-button')
    .filter({ has: page.locator('vaadin-icon[src$="/lucide/palette.svg"]') }).click();
  await page.getByRole('menuitem', { name: 'Appearance', exact: true }).click();
  const picker = page.locator('.appearance-picker');
  await expect(picker).toBeVisible();
  await expect(picker).toHaveCSS('align-items', 'normal');
  await expect(picker).toHaveCSS('background-color', 'rgba(0, 0, 0, 0)');
  await expect(page.getByRole('radio', { name: 'Lime Brand file', exact: true }))
    .toHaveAttribute('aria-checked', 'true');
  await expect(page.getByText('Changes take effect when you click Apply.', { exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Close', exact: true }))
    .not.toHaveAttribute('theme', /error/);
  const cards = picker.locator('.apr__cards').first();
  await expect.poll(() => cards.evaluate(element =>
    getComputedStyle(element).gridTemplateColumns.split(' ').length)).toBeGreaterThan(1);
  await page.getByRole('radio', { name: 'Payvora Brand file', exact: true }).click();
  expect(await page.evaluate(() =>
    JSON.parse(localStorage.getItem('vaadin-aura-theme')!).s)).toBe('brand-aura-lime.css');
  await page.getByRole('button', { name: 'Apply', exact: true }).click();
  await expect.poll(() => page.evaluate(() =>
    JSON.parse(localStorage.getItem('vaadin-aura-theme')!).s)).toBe('brand-aura-payvora.css');
});
