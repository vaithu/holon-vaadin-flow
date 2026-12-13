import { expect, test } from '@playwright/test';

for (const brand of ['payvora', 'tailadmin']) {
  test(`${brand} detail selection follows the theme unless explicitly overridden`, async ({ page }) => {
    await page.addInitScript(brand => {
      localStorage.setItem('vaadin-theme', 'light');
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: `brand-aura-${brand}.css`, p: {}, f: '',
      }));
    }, brand);
    await page.goto('/crm-customer-detail?id=157&as=admin');
    const layout = page.locator('.master-detail-container');
    const selected = layout.locator('vaadin-grid.mdl-master-grid')
      .locator('[part~="first-column-cell"][part~="mdl-selected"]').first();
    await expect(selected).toBeVisible();

    const themeColour = await layout.evaluate(element => {
      const probe = document.createElement('span');
      probe.style.color = 'var(--app-primary-color)';
      element.append(probe);
      const colour = getComputedStyle(probe).color;
      probe.remove();
      return colour;
    });
    await expect(selected).toHaveCSS('box-shadow', `${themeColour} 4px 0px 0px 0px inset`);
    const defaultBackground = await selected.evaluate(element => getComputedStyle(element).backgroundColor);

    await layout.evaluate(element => element.classList.add('mdl-accent--blue'));
    await expect(selected).toHaveCSS('box-shadow', 'rgb(24, 100, 255) 4px 0px 0px 0px inset');
    expect(await selected.evaluate(element => getComputedStyle(element).backgroundColor))
      .not.toBe(defaultBackground);

    await layout.evaluate(element => {
      element.classList.remove('mdl-accent--blue');
      const style = document.createElement('style');
      style.textContent = '.test-custom-accent { --mdl-selected-accent: #a12345; }';
      document.head.append(style);
      element.classList.add('test-custom-accent');
    });
    await expect(selected).toHaveCSS('box-shadow', 'rgb(161, 35, 69) 4px 0px 0px 0px inset');

    await layout.evaluate(element => element.classList.remove('test-custom-accent'));
    await expect(selected).toHaveCSS('box-shadow', `${themeColour} 4px 0px 0px 0px inset`);
  });
}
