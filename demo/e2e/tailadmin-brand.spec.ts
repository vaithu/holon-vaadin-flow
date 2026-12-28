import { expect, test } from '@playwright/test';

const sizes = [
  { name: 'desktop', width: 1280, height: 800 },
  { name: 'phone-390', width: 390, height: 844 },
  { name: 'phone-320', width: 320, height: 640 },
];

for (const size of sizes) {
  test(`tailadmin preset at ${size.name}`, async ({ page }) => {
    await page.setViewportSize({ width: size.width, height: size.height });
    await page.addInitScript(() => {
      localStorage.setItem('vaadin-theme', 'light');
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: 'brand-aura-tailadmin.css', p: {}, f: '',
      }));
    });
    await page.goto('/crm-customers?as=admin');
    const card = page.locator('.entity-list__card').first();
    await expect(card).toBeVisible();

    // the preset loads asynchronously (its font @import delays the load event)
    const token = (name: string) => page.evaluate(
      n => getComputedStyle(document.documentElement).getPropertyValue(n).trim(), name);
    await expect.poll(() => token('--ta-finish'), { timeout: 30000 }).toBe('card');
    expect(await token('--radius-lg')).toBe('1rem');

    // card: hairline, no shadow, 16px radius
    await expect(card).toHaveCSS('border-top-width', '1px');
    await expect(card).toHaveCSS('box-shadow', 'none');
    await expect(card).toHaveCSS('border-top-left-radius', '16px');

    // the phone list renders no grid; on desktop a table in the card gets no second frame
    const grid = page.locator('.entity-list__card vaadin-grid').first();
    if (size.width >= 768) {
      await expect(grid).toBeVisible();
      await expect(grid).toHaveCSS('border-top-width', '0px');
      const header = await grid.evaluate(g => {
        const cell = g.shadowRoot!.querySelector('[part~="header-cell"]') as HTMLElement | null;
        return cell ? getComputedStyle(cell).backgroundColor : 'none';
      });
      expect(header).toBe('rgba(0, 0, 0, 0)');
    }

    if (size.width >= 768) {
      // KPI cards carry the hairline too
      await expect(page.locator('.highlight').first()).toHaveCSS('border-top-width', '1px');
      // tertiary buttons are bordered outside the app bar
      const tertiary = page.locator('vaadin-button[theme~="tertiary"]:not(.material-app-bar *, .sidenav-host *)').first();
      await expect(tertiary).toHaveCSS('border-top-width', '1px');
    }

    await page.screenshot({ path: `test-results/tailadmin-${size.name}.png`, fullPage: false });
  });
}

test('tailadmin panels: one padding layer, plain title, no header band', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('vaadin-theme', 'light');
    localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: 'brand-aura-tailadmin.css', p: {}, f: '' }));
  });
  await page.goto('/crm-customers/10000?as=admin');
  const panel = page.locator('.iyen-panel').first();
  await expect(panel).toBeVisible();
  await expect.poll(() => panel.evaluate(p => getComputedStyle(p).boxShadow), { timeout: 30000 }).toBe('none');
  await expect(panel).toHaveCSS('padding-top', '0px');
  const header = panel.locator(':scope > .panel-header');
  await expect(header).toHaveCSS('background-color', 'rgba(0, 0, 0, 0)');
  await expect(header).toHaveCSS('border-bottom-width', '0px');
  await expect(header).toHaveCSS('padding-left', '24px');
  await expect(panel.locator(':scope > .panel-content')).toHaveCSS('padding-left', '24px');
  await page.screenshot({ path: 'test-results/tailadmin-panel.png' });
});
