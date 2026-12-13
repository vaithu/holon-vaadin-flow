import { expect, test } from '@playwright/test';

for (const scheme of ['light', 'dark']) {
  test(`Lime ${scheme} uses the rounded CRM palette`, async ({ page }) => {
    await page.addInitScript(scheme => {
      localStorage.setItem('vaadin-theme', scheme);
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: 'brand-aura-lime.css', p: {}, f: '',
      }));
    }, scheme);
    await page.goto('/crm-customers?as=admin');
    await expect(page.getByRole('heading', { name: 'Customers', exact: true })).toBeVisible();
    await expect(page.locator('.app-view')).toHaveCSS('background-color',
      scheme === 'light' ? 'rgb(245, 244, 249)' : 'rgb(20, 20, 24)');
    const button = page.getByRole('button', { name: 'New customer', exact: true });
    await expect(button).toHaveCSS('background-color', 'rgb(201, 245, 0)');
    await expect(button).toHaveCSS('color', 'rgb(12, 12, 12)');
    await expect(page.locator('.highlight').first()).toHaveCSS('border-top-width', '0px');
    await expect(page.locator('.highlight').first()).toHaveCSS('border-radius', '24px');
    const item = page.locator('.sidenav-host vaadin-side-nav-item[current]');
    expect(await item.evaluate(element =>
      getComputedStyle(element.shadowRoot!.querySelector('[part="content"]')!).backgroundColor))
      .toBe(scheme === 'light' ? 'rgb(12, 12, 12)' : 'rgb(245, 245, 247)');
    const checkbox = page.getByRole('checkbox', { name: 'Select Row 1', exact: true });
    await checkbox.check();
    await expect(checkbox).toBeChecked();
    await page.goto('/new-customer-crm');
    const header = page.locator('.material-header--sticky');
    await expect(header).toBeVisible();
    await expect(header).toHaveCSS('position', 'sticky');
    await expect(header).toHaveCSS('background-color',
      scheme === 'light' ? 'rgb(255, 255, 255)' : 'rgb(32, 32, 38)');
    const stickyTop = await page.locator('vaadin-app-layout').evaluate(element =>
      element.shadowRoot!.querySelector('[part="content"]')!.getBoundingClientRect().top);
    await page.locator('vaadin-app-layout').evaluate(element => {
      const content = element.shadowRoot!.querySelector<HTMLElement>('[part="content"]');
      if (!content) throw new Error('App layout has no content container');
      content.scrollTop = 500;
      if (content.scrollTop === 0) throw new Error('Form did not scroll');
    });
    await expect.poll(() => header.evaluate(element => element.getBoundingClientRect().top))
      .toBe(stickyTop);
    await expect(header).not.toHaveCSS('background-color', 'rgba(0, 0, 0, 0)');
  });
}
