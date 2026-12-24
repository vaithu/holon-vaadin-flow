import { expect, test } from '@playwright/test';

test('static and data-bound grid icons render locally served SVGs', async ({ page }) => {
  test.setTimeout(120_000);
  await page.goto('/lit-renderer-builder');
  for (const name of ['arrow-up', 'minus', 'arrow-down']) {
    await expect.poll(() => page.locator('.gcb-media vaadin-icon').evaluateAll((elements, name) => {
      const icons = elements.filter(icon =>
        (icon as HTMLElement & { src: string }).src?.endsWith(`/lucide/${name}.svg`));
      return icons.length > 0 && icons.every(icon => !!icon.shadowRoot?.querySelector('#svg-group > *'));
    }, name), { timeout: 60_000 }).toBe(true);
  }
  await expect(page.locator('vaadin-grid vaadin-icon[src$="/lucide/chevron-right.svg"]').first()).toBeAttached();
  await expect(page.locator('vaadin-grid vaadin-icon[icon^="vaadin:"]')).toHaveCount(0);

  const sources = await page.locator('vaadin-icon').evaluateAll(icons =>
    [...new Set(icons.map(icon => (icon as HTMLElement & { src?: string }).src ?? icon.getAttribute('src'))
      .filter((src): src is string => !!src?.includes('/lucide/')))]);
  expect(sources.length).toBeGreaterThan(0);
  for (const src of sources) {
    const url = new URL(src, page.url());
    expect(url.origin).toBe(new URL(page.url()).origin);
    const response = await page.request.get(url.href);
    expect(response.ok(), src).toBe(true);
    expect(await response.text(), src).toContain('<svg');
  }
});

test('navigation and its search and collapse controls use SVG sources', async ({ page }) => {
  await page.goto('/lit-renderer-builder');
  const nav = page.locator('app-side-nav');
  await expect(nav.locator('vaadin-icon[src*="/lucide/"]').first()).toBeAttached();
  await expect(nav.locator('.sidenav-search vaadin-icon')).toHaveAttribute('src', 'assets/lucide/search.svg');
  await expect(nav.locator('.sidenav-collapse-toggle vaadin-icon')).toHaveAttribute('src', 'assets/lucide/chevron-left.svg');
  await expect(nav.locator('vaadin-icon[icon^="vaadin:"]')).toHaveCount(0);
});
