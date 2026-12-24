import { test, expect, type Page } from '@playwright/test';

for (const brand of ['lime', 'payvora', 'acme']) {
  test(`${brand} shell is edge-to-edge with square page headers and a right-edge scroller`, async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 1000 });
    await page.addInitScript(brand => {
      localStorage.setItem('vaadin-theme', 'mixed');
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: `brand-aura-${brand}.css`, p: {}, f: '' }));
    }, brand);
    await page.goto('/crm-customers-new');
    await expect(page.getByRole('heading', { name: 'New customer', exact: true })).toBeVisible();
    const customer = page.getByRole('textbox', { name: 'Customer', exact: true });
    const fieldStyle = () => customer.evaluate(input => {
      const host = input.closest('vaadin-text-field')!;
      const style = getComputedStyle(host.shadowRoot!.querySelector('[part="input-field"]')!);
      return { border: style.borderColor, shadow: style.boxShadow, outline: style.outlineStyle };
    });
    const idle = await fieldStyle();
    await customer.click();
    await page.mouse.move(0, 0);
    await expect.poll(async () => (await fieldStyle()).border).not.toBe(idle.border);
    expect((await fieldStyle()).shadow).toContain('inset');
    expect((await fieldStyle()).outline).toBe('none');
    await page.getByRole('textbox', { name: 'City', exact: true }).click();
    await customer.click();
    await expect.poll(async () => (await fieldStyle()).shadow).toBe('none');
    expect((await fieldStyle()).border).not.toBe(idle.border);
    const bounds = () => page.evaluate(() => {
      const app = document.querySelector('vaadin-app-layout')!;
      const content = app.shadowRoot!.querySelector('[part="content"]')!;
      const navbar = app.shadowRoot!.querySelector('[part~="navbar-top"]')!;
      const header = document.querySelector('.ecf > .material-header')!;
      const rect = content.getBoundingClientRect();
      return {
        right: rect.right, viewport: innerWidth,
        headerLeft: header.getBoundingClientRect().left, contentLeft: rect.left,
        headerWidth: header.getBoundingClientRect().width, availableWidth: content.clientWidth,
        navbarRight: navbar.getBoundingClientRect().right,
        radius: getComputedStyle(content).borderRadius,
        headerRadius: getComputedStyle(header).borderRadius,
        border: getComputedStyle(content).borderRightWidth,
        scrollable: content.scrollHeight > content.clientHeight,
      };
    });
    await expect.poll(async () => (await bounds()).right).toBe(1440);
    for (let state = 0; state < 2; state++) {
      const layout = await bounds();
      expect(layout.right).toBe(layout.viewport);
      expect(layout.navbarRight).toBe(layout.viewport);
      expect(layout.headerLeft).toBe(layout.contentLeft);
      expect(Math.abs(layout.headerWidth - layout.availableWidth)).toBeLessThanOrEqual(0.5);
      expect(layout.radius).toBe('0px');
      expect(layout.headerRadius).toBe('0px');
      expect(layout.border).toBe('0px');
      expect(layout.scrollable).toBe(true);
      if (state === 0) {
        await page.getByRole('button', { name: 'Toggle navigation panel', exact: true }).click();
        await expect.poll(async () => (await bounds()).contentLeft).toBe(0);
      }
    }
  });
}

async function gallery(page: Page) {
  await page.locator('vaadin-button')
    .filter({ has: page.locator('vaadin-icon[src$="/lucide/palette.svg"]') }).click();
  await page.getByRole('menuitem', { name: 'Appearance', exact: true }).click();
}

test('Payvora is discovered and applies its green accent, grey canvas and round popups', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'light'));
  await page.goto('/sales-invoices');
  await gallery(page);
  await page.getByRole('radio', { name: 'Payvora Brand file', exact: true }).click();
  await expect.poll(() => page.evaluate(() =>
    document.documentElement.style.getPropertyValue('--dialog-radius').trim())).toBe('1.75rem');
  await page.getByRole('button', { name: 'Apply', exact: true }).click();
  await expect.poll(() => page.evaluate(() =>
    JSON.parse(localStorage.getItem('vaadin-aura-theme') || 'null')?.s)).toBe('brand-aura-payvora.css');
  await page.reload();
  await page.evaluate(() => document.fonts.load('400 15px Inter'));
  await page.evaluate(() => document.fonts.ready);
  await expect(page.locator('.app-view')).toHaveCSS('font-family', /Inter/);
  await expect(page.getByText('Reached end of data', { exact: true })).not.toBeVisible();
  await expect(page).toHaveScreenshot('payvora-light-sales-invoices.png', { animations: 'disabled' });

  await page.goto('/payvora-payments');
  await expect(page.getByRole('heading', { name: 'Payments', exact: true }).first()).toBeVisible();
  const table = page.locator('.iyen-panel vaadin-grid').first();
  await expect(table).toHaveCSS('border-radius', '0px');
  await expect(table).toHaveCSS('border-top-width', '0px');
  await expect(page.locator('.iyen-panel').first()).toHaveCSS('border-radius', '24px');
  await expect(page.getByRole('button', { name: 'Export', exact: true })).toHaveCSS('--vaadin-button-border-radius', '9999px');
  await expect(page).toHaveScreenshot('payvora-light-payments.png', { animations: 'disabled', maxDiffPixels: 10 });

  await page.goto('/quotations/new');
  await page.getByText('Add item', { exact: true }).first().click();
  const cell = page.locator('.ile-cell').first();
  await expect(cell).toBeVisible();
  expect(await cell.evaluate(element => {
    const style = getComputedStyle(element.shadowRoot!.querySelector('[part~="input-field"]')!);
    return style.borderTopWidth;
  })).toBe('1px');
  await expect(page.locator('.line-item-editor vaadin-grid')).toHaveCSS('border-radius', '0px');
  await expect(page.locator('.line-item-editor')).toHaveScreenshot('payvora-line-items.png',
    { animations: 'disabled', style: '.sab { visibility: hidden !important; }' });

  await page.goto('/crm-customers-new');
  await expect(page.locator('.fsc .material-header').first()).toHaveCSS('border-top-width', '0px');
  await expect(page.locator('.fsc .material-header').first()).toHaveCSS('border-radius', '0px');
  await expect(page.locator('.fsc').first()).toHaveCSS('opacity', '1');
  await expect(page.getByRole('button', { name: 'Discard', exact: true }).first()).toHaveCSS('box-shadow', 'none');
  await expect(page).toHaveScreenshot('payvora-new-customer.png', { animations: 'disabled' });

  await gallery(page);
  await page.getByRole('radio', { name: 'Lime Brand file', exact: true }).click();
  await expect.poll(() => page.evaluate(() =>
    document.documentElement.style.getPropertyValue('--payvora-finish').trim())).toBe('');
  await page.getByRole('button', { name: 'Apply', exact: true }).click();
});


