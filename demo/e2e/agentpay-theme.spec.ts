import { expect, test } from '@playwright/test';

for (const scheme of ['dark', 'light']) {
  test(`AgentPay ${scheme} palette and neutral navigation`, async ({ page }) => {
    await page.addInitScript(scheme => {
      localStorage.setItem('vaadin-theme', scheme);
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: 'brand-aura-agentpay.css', p: {}, f: '',
      }));
    }, scheme);
    await page.goto('/crm-customers?as=admin');
    await expect(page.getByRole('heading', { name: 'Customers', exact: true })).toBeVisible({ timeout: 45_000 });
    const dark = scheme === 'dark';
    await expect(page.locator('.app-view')).toHaveCSS('background-color',
      dark ? 'rgb(9, 10, 12)' : 'rgb(245, 246, 248)');
    await expect(page.locator('.highlight').first()).toHaveCSS('background-color',
      dark ? 'rgb(20, 23, 28)' : 'rgb(255, 255, 255)');
    const metric = page.locator('.highlight').first();
    await expect(metric).toHaveCSS('border-top-width', '1px');
    await expect(metric).toHaveCSS('padding', '11px 14px');
    await expect(metric.locator('.highlight__value')).toHaveCSS('font-size', '32px');
    await expect(metric.locator('.highlight__value')).toHaveCSS('font-family', 'Inter, system-ui, sans-serif');
    await expect(metric.locator('.highlight__heading')).toHaveCSS('text-transform', 'none');
    await expect(metric.locator('.highlight__details')).toHaveCSS('font-size', '13px');
    await expect.poll(() => metric.evaluate(element => element.getBoundingClientRect().height))
      .toBeLessThan(130);
    await expect(page.locator('.material-app-bar')).toHaveCSS('background-color',
      dark ? 'rgb(9, 10, 12)' : 'rgb(245, 246, 248)');
    expect(await page.locator('.highlight__value').evaluateAll(elements =>
      elements.every(element => element.scrollWidth <= element.clientWidth))).toBe(true);
    expect(await page.locator('vaadin-app-layout').evaluate(element =>
      getComputedStyle(element.shadowRoot!.querySelector('[part~="navbar"]')!).borderBottomWidth))
      .toBe('1px');
    const current = page.locator('.sidenav-host vaadin-side-nav-item[current]');
    expect(await current.evaluate(element =>
      getComputedStyle(element.shadowRoot!.querySelector('[part="content"]')!).backgroundColor))
      .toBe(dark ? 'rgb(26, 30, 36)' : 'rgb(239, 241, 245)');
    await expect(page.getByRole('button', { name: 'New customer', exact: true }))
      .toHaveCSS('--btn-primary-bg', '#315efb');
    await page.getByRole('checkbox', { name: 'Select Row 1', exact: true }).check();
    await expect(page.getByRole('checkbox', { name: 'Select Row 1', exact: true })).toBeChecked();
  });
}
