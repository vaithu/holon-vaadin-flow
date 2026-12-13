import { test, expect, type Page } from '@playwright/test';

async function gallery(page: Page) {
  await page.locator('vaadin-button')
    .filter({ has: page.locator('vaadin-icon[icon="vaadin:adjust"]') }).click();
  await page.getByText('Themes…', { exact: true }).click();
}

async function veloraReady(page: Page) {
  await expect.poll(() => page.evaluate(() =>
    document.documentElement.style.getPropertyValue('--velora-finish').trim())).toBe('soft');
  await page.evaluate(() => document.fonts.ready);
}

test('Velora is discovered, previews, persists and reverts without leaking its finish', async ({ page }) => {
  await page.goto('/sales-invoices');
  const navbar = () => page.locator('vaadin-app-layout').evaluate(element =>
    getComputedStyle(element.shadowRoot!.querySelector('[part~="navbar"]')!).backgroundColor);
  const before = await navbar();
  await gallery(page);
  await page.getByRole('button', { name: 'Velora', exact: true }).click();
  await veloraReady(page);
  expect(await navbar()).toBe('rgb(36, 84, 97)');
  await page.getByRole('button', { name: 'Revert', exact: true }).click();
  await expect.poll(navbar).toBe(before);
  await gallery(page);
  await page.getByRole('button', { name: 'Velora', exact: true }).click();
  await veloraReady(page);
  await page.getByRole('button', { name: 'Apply', exact: true }).click();
  await expect.poll(() => page.evaluate(() =>
    JSON.parse(localStorage.getItem('vaadin-aura-theme') || 'null')?.s)).toBe('brand-aura-velora.css');
  await page.reload();
  await veloraReady(page);
  expect(await navbar()).toBe('rgb(36, 84, 97)');
});

for (const scheme of ['light', 'dark']) {
  for (const route of ['sales-invoices', 'inputs']) {
    test(`Velora ${scheme} ${route}`, async ({ page }) => {
      await page.setViewportSize({ width: 1440, height: 1000 });
      await page.addInitScript(scheme => {
        localStorage.setItem('vaadin-theme', scheme);
        localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: 'brand-aura-velora.css', p: {}, f: '' }));
      }, scheme);
      await page.goto(`/${route}`);
      await veloraReady(page);
      await expect(page.locator('.app-view')).toBeVisible();
      await expect(page.locator('.app-view')).toHaveCSS('font-family', /Outfit/);
      const field = page.locator('.app-bar__search');
      await expect(field).toBeVisible();
      expect(await field.evaluate(element =>
        getComputedStyle(element.shadowRoot!.querySelector('[part~="input-field"]')!).color))
        .toBe('rgb(243, 251, 250)');
      if (route === 'sales-invoices') {
        await expect(page.getByText('INV-2026-0106', { exact: true })).toBeVisible();
        await expect(page.getByText('Reached end of data', { exact: true })).not.toBeVisible();
      }
      await expect(page).toHaveScreenshot(`velora-${scheme}-${route}.png`, { animations: 'disabled' });
    });
  }
}
