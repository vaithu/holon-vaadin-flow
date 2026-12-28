import { expect, test } from '@playwright/test';
import { readdirSync } from 'node:fs';

test('Appearance defaults to Acme on mobile without a saved brand', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.addInitScript(() => localStorage.removeItem('vaadin-aura-theme'));
  await page.goto('/new-customer-crm');

  await expect(page.locator('.ecf')).toBeVisible();
  await expect(page.locator('link[data-aura-preset="brand-aura-acme.css"]')).toHaveAttribute('media', 'all');
});

test('Appearance defaults to Lime on desktop without a saved brand', async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.addInitScript(() => localStorage.removeItem('vaadin-aura-theme'));
  await page.goto('/new-customer-crm');

  await expect(page.locator('.ecf')).toBeVisible();
  await expect(page.locator('link[data-aura-preset="brand-aura-lime.css"]')).toHaveAttribute('media', 'all');
});

const brands = readdirSync(new URL('../../core/src/main/resources/META-INF/resources/', import.meta.url))
  .filter(filename => /^brand-aura-[a-z0-9-]+\.css$/.test(filename))
  .map(filename => filename.slice('brand-aura-'.length, -'.css'.length))
  .sort();

for (const brand of brands) {
  test(`Highlight accent borders survive the ${brand} brand`, async ({ page }) => {
    await page.addInitScript((brand) => {
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: `brand-aura-${brand}.css` }));
    }, brand);
    await page.goto('/highlight');

    await expect(page.locator(`link[data-aura-preset="brand-aura-${brand}.css"]`))
      .toHaveAttribute('media', 'all');
    const cards = page.locator('.highlight[class*="highlight--accent-"]');
    await expect(cards.first()).toBeVisible();
    for (const card of await cards.all()) {
      await expect(card).toHaveCSS('border-left-width', '3px');
      await expect(card).toHaveCSS('border-left-style', 'solid');
      const accentColor = await card.evaluate((element) => {
        const accent = [...element.classList].find(name => name.startsWith('highlight--accent-'))!;
        const probe = document.createElement('span');
        probe.style.color = `var(--highlight-color-${accent.slice('highlight--accent-'.length)})`;
        element.appendChild(probe);
        const color = getComputedStyle(probe).color;
        probe.remove();
        return color;
      });
      await expect(card).toHaveCSS('border-left-color', accentColor);
    }
    await expect(page.locator('.highlight').first())
      .toHaveCSS('border-left-width', brand === 'lime' ? '0px' : '1px');
  });
}
