import { test, expect, devices, type Page } from '@playwright/test';

for (const scheme of ['light', 'mixed']) {
  test(`Payvora ${scheme} save notifications are compact and keyboard-dismissible`, async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 1000 });
    await page.addInitScript(scheme => {
      localStorage.setItem('vaadin-theme', scheme);
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: 'brand-aura-payvora.css', p: {}, f: '' }));
    }, scheme);
    await page.goto('/notification');
    await page.getByRole('button', { name: 'Preview saved notification', exact: true }).click();
    const toast = page.getByRole('alert').filter({ hasText: 'Customer saved' });
    await expect(toast).toBeVisible();
    const close = toast.getByRole('button', { name: 'Close', exact: true });
    await expect(close).toHaveCSS('border-width', '0px');
    await expect(close).toHaveCSS('background-color', 'rgba(0, 0, 0, 0)');
    await expect(close).toHaveCSS('box-shadow', 'none');
    const size = await close.boundingBox();
    expect(size!.width).toBe(32);
    expect(size!.height).toBe(32);
    const cardSize = await toast.evaluate(element => {
      const rect = element.shadowRoot!.querySelector('[part="overlay"]')!.getBoundingClientRect();
      return { width: rect.width, height: rect.height };
    });
    expect(cardSize.height).toBeLessThanOrEqual(60);
    expect(cardSize.width).toBeLessThanOrEqual(320);
    await page.mouse.move(0, 0);
    await expect(toast).toHaveScreenshot(`payvora-${scheme}-save-notification.png`,
      { animations: 'disabled', maxDiffPixelRatio: 0.01 });
    await expect(toast).toBeVisible();
    await close.focus();
    await close.press('Enter');
    await expect(toast).not.toBeVisible();
    await page.getByRole('button', { name: 'Notification with Close Button', exact: true }).click();
    const manual = page.getByRole('alert').filter({ hasText: 'Close me manually' });
    await expect(manual.getByRole('button', { name: 'Close', exact: true })).toHaveCSS('border-width', '0px');
    await manual.getByRole('button', { name: 'Close', exact: true }).click();
    await expect(manual).not.toBeVisible();
  });
}

async function schemeState(page: Page) {
  await expect(page.locator('.sidenav-host')).toBeVisible();
  return page.evaluate(() => {
    const layout = document.querySelector('vaadin-app-layout')!;
    const nav = document.querySelector('.sidenav-host')!;
    const icon = nav.querySelector('vaadin-side-nav-item vaadin-icon')!;
    const content = layout.shadowRoot!.querySelector('[part~="content"]')!;
    const style = getComputedStyle(nav);
    return {
      scheme: document.documentElement.dataset.colorScheme,
      nav: style.colorScheme,
      content: getComputedStyle(content).colorScheme,
      icon: getComputedStyle(icon).color,
    };
  });
}

test('four schemes persist, mixed separates navigation and content, and icons follow the accent', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.addInitScript(() => {
    if (!localStorage.getItem('vaadin-theme')) localStorage.setItem('vaadin-theme', 'light');
    localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: 'brand-aura-payvora.css', p: {}, f: '' }));
  });
  await page.goto('/sales-invoices');
  for (const scheme of ['Light', 'Dark', 'Mixed', 'Light']) {
    await page.locator('vaadin-button').filter({ has: page.locator('vaadin-icon[icon="vaadin:adjust"]') }).click();
    await page.getByText(scheme, { exact: true }).click();
    await page.mouse.move(0, 0);
    await expect.poll(async () => (await schemeState(page)).scheme).toBe(scheme.toLowerCase());
    const state = await schemeState(page);
    expect(state.nav).toBe(scheme === 'Light' ? 'light' : 'dark');
    expect(state.content).toBe(scheme === 'Dark' ? 'dark' : 'light');
    expect(state.icon).toBe(scheme === 'Light' ? 'rgb(47, 122, 85)' : 'rgb(154, 217, 102)');
    expect(await page.locator('.pagination__link--active').evaluate(element =>
      getComputedStyle(element).backgroundColor)).toBe(await page.locator('vaadin-button[theme~="primary"]').first()
      .evaluate(element => getComputedStyle(element).backgroundColor));
  }
  await openGallery(page);
  await page.getByRole('button', { name: 'Mixed', exact: true }).click();
  await page.getByRole('button', { name: 'Revert', exact: true }).click();
  await page.reload();
  await expect.poll(async () => (await schemeState(page)).scheme).toBe('mixed');
  await expect(page.getByText('Reached end of data', { exact: true })).not.toBeVisible();
  await expect(page).toHaveScreenshot('aura-mixed-payvora.png', { animations: 'disabled', maxDiffPixelRatio: 0.01 });
  await openGallery(page);
  await page.getByRole('button', { name: 'Enterprise', exact: true }).click();
  await expect.poll(async () => (await schemeState(page)).nav).toBe('dark');
  expect(await page.locator('.sidenav-host').evaluate(element =>
    getComputedStyle(element).color)).not.toBe('rgba(0, 0, 0, 0)');
  await page.getByRole('button', { name: 'Revert', exact: true }).click();
});

test('Auto follows system changes without reload', async ({ page }) => {
  await page.emulateMedia({ colorScheme: 'light' });
  await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'auto'));
  await page.goto('/sales-invoices');
  await expect.poll(async () => (await schemeState(page)).scheme).toBe('auto');
  const light = (await schemeState(page)).icon;
  await page.emulateMedia({ colorScheme: 'dark' });
  await expect.poll(async () => (await schemeState(page)).icon).not.toBe(light);
  await page.emulateMedia({ colorScheme: 'light' });
  await expect.poll(async () => (await schemeState(page)).icon).toBe(light);
});

test('Mixed customer detail keeps panel titles and master rows dark on light surfaces', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.addInitScript(() => {
    localStorage.setItem('vaadin-theme', 'mixed');
    localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: 'brand-aura-payvora.css', p: {}, f: '' }));
  });
  await page.goto('/crm-customer-detail?id=2029');
  await expect(page.locator('.panel-title').first()).toBeVisible();
  await expect.poll(() => page.locator('.panel-title').first().evaluate(element =>
    getComputedStyle(element).color)).toBe('rgb(17, 17, 17)');
  await expect(page.locator('.mli-vendor').first()).toHaveCSS('color', 'rgb(17, 17, 17)');
  await expect(page.locator('.mli-amt').first()).toHaveCSS('color', 'rgb(17, 17, 17)');
  await expect(page).toHaveScreenshot('aura-mixed-customer-detail.png',
    { animations: 'disabled', maxDiffPixelRatio: 0.01 });
});

async function openGallery(page: Page) {
  await page.locator('vaadin-button')
    .filter({ has: page.locator('vaadin-icon[icon="vaadin:adjust"]') }).click();
  await page.getByText('Themes…', { exact: true }).click();
  await expect(page.getByRole('button', { name: 'TailAdmin', exact: true })).toBeVisible();
}

async function chooseTailAdmin(page: Page) {
  await openGallery(page);
  await page.getByRole('button', { name: 'TailAdmin', exact: true }).click();
  await expect.poll(() => page.evaluate(() =>
    document.documentElement.style.getPropertyValue('--btn-primary-bg').trim())).toBe('#575bf9');
}

async function appearance(page: Page) {
  await expect(page.locator('vaadin-side-nav-item[current]')).toBeVisible();
  await expect(page.locator('vaadin-grid').first()).toBeVisible();
  return page.evaluate(() => {
    const layout = document.querySelector('vaadin-app-layout')!;
    const part = (element: Element, name: string) =>
      element.shadowRoot!.querySelector(`[part~="${name}"]`)!;
    const drawer = getComputedStyle(part(layout, 'drawer'));
    const grid = document.querySelector('vaadin-grid')!;
    const header = getComputedStyle(part(grid, 'header-cell'));
    const cell = getComputedStyle([...grid.shadowRoot!.querySelectorAll('[part~="body-cell"]')]
      .find(element => element.getBoundingClientRect().height > 0)!);
    const current = document.querySelector('vaadin-side-nav-item[current]')!;
    const active = getComputedStyle(part(current, 'content'));
    const primary = document.querySelector('vaadin-button[theme~="primary"]')!;
    const search = document.querySelector('.grid-toolbar__search')!;
    const field = getComputedStyle(part(search, 'input-field'));
    return {
      drawerWidth: drawer.width, drawerBackground: drawer.backgroundColor,
      bodyFont: getComputedStyle(document.body).fontFamily,
      activeBackground: active.backgroundColor, activeColor: active.color,
      activeBorder: active.borderColor,
      headerBackground: header.backgroundColor, headerTransform: header.textTransform,
      headerSize: header.fontSize, cellSize: cell.fontSize, cellHeight: cell.height,
      primaryBackground: getComputedStyle(primary).backgroundColor,
      fieldBackground: field.backgroundColor, fieldBorder: field.borderColor, fieldHeight: field.height,
    };
  });
}

test('TailAdmin previews complete styling, applies and survives reload', async ({ page }) => {
  await page.setViewportSize({ width: 1854, height: 900 });
  await page.goto('/sales-invoices');
  await chooseTailAdmin(page);
  await page.getByRole('button', { name: 'Apply', exact: true }).click();
  await expect.poll(() => page.evaluate(() =>
    JSON.parse(localStorage.getItem('vaadin-aura-theme') || 'null')?.s)).toBe('brand-aura-tailadmin.css');
  await page.reload();
  await expect.poll(() => page.evaluate(() =>
    document.documentElement.style.getPropertyValue('--btn-primary-bg').trim())).toBe('#575bf9');
  await page.evaluate(() => document.fonts.ready);
  const styles = await appearance(page);
  expect(styles.drawerWidth).toBe('278px');
  expect(styles.drawerBackground).toBe('rgb(255, 255, 255)');
  expect(styles.bodyFont).toContain('Outfit');
  expect(styles.activeBackground).toBe('rgb(237, 243, 254)');
  expect(styles.activeColor).toBe('rgb(87, 91, 249)');
  expect(styles.activeBorder).toBe('rgba(0, 0, 0, 0)');
  expect(styles.headerBackground).toBe('rgb(255, 255, 255)');
  expect(styles.headerTransform).toBe('none');
  expect(styles.headerSize).toBe('12px');
  expect(styles.cellSize).toBe('14px');
  expect(parseFloat(styles.cellHeight)).toBeGreaterThanOrEqual(80);
  expect(styles.primaryBackground).toBe('rgb(87, 91, 249)');
  expect(styles.fieldBackground).toBe('rgb(255, 255, 255)');
  expect(styles.fieldBorder).toBe('rgb(208, 213, 221)');
  expect(styles.fieldHeight).toBe('44px');
  await expect(page).toHaveScreenshot('tailadmin-sales-invoices.png', { animations: 'disabled' });
});

test('Revert and Escape restore the previous brand without leaking preset rules', async ({ page }) => {
  await page.goto('/sales-invoices');
  const baseline = await appearance(page);
  await chooseTailAdmin(page);
  await page.getByRole('button', { name: 'Revert', exact: true }).click();
  await expect.poll(async () => (await appearance(page)).drawerWidth).toBe(baseline.drawerWidth);
  expect(await appearance(page)).toEqual(baseline);
  await chooseTailAdmin(page);
  await page.keyboard.press('Escape');
  await expect.poll(async () => (await appearance(page)).drawerWidth).toBe(baseline.drawerWidth);
  expect(await appearance(page)).toEqual(baseline);
});

test('switching from TailAdmin to another preset removes TailAdmin dimensions', async ({ page }) => {
  await page.goto('/sales-invoices');
  await chooseTailAdmin(page);
  await page.getByRole('button', { name: 'Gradient', exact: true }).click();
  await expect.poll(async () => (await appearance(page)).drawerWidth).toBe('225px');
  await expect.poll(() => page.locator('vaadin-app-layout').evaluate(element =>
    getComputedStyle(element.shadowRoot!.querySelector('[part~="drawer"]')!).backgroundImage))
    .toContain('linear-gradient');
  await page.getByRole('button', { name: 'Apply', exact: true }).click();
});

for (const scheme of ['light', 'dark']) {
  test(`TailAdmin fields follow the ${scheme} palette`, async ({ page }) => {
    await page.addInitScript(scheme => {
      localStorage.setItem('vaadin-theme', scheme);
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: 'brand-aura-tailadmin.css', p: {}, f: '' }));
    }, scheme);
    await page.goto('/inputs');
    await expect.poll(() => page.evaluate(() =>
      document.documentElement.style.getPropertyValue('--btn-primary-bg').trim())).toBe('#575bf9');
    const field = page.locator('vaadin-text-field').filter({
      has: page.locator('input[placeholder="Enter your name"]'),
    });
    await expect(field).toBeVisible();
    const styles = await field.evaluate(element => {
      const style = getComputedStyle(element.shadowRoot!.querySelector('[part~="input-field"]')!);
      return { background: style.backgroundColor, border: style.borderColor, height: style.height };
    });
    expect(styles.background).toBe(scheme === 'light' ? 'rgb(255, 255, 255)' : 'rgb(16, 24, 40)');
    expect(styles.border).toBe(scheme === 'light' ? 'rgb(208, 213, 221)' : 'rgb(52, 64, 84)');
    expect(styles.height).toBe('44px');
    await page.evaluate(() => document.fonts.ready);
    await expect(page).toHaveScreenshot(`tailadmin-inputs-${scheme}.png`, { animations: 'disabled' });
  });
}

for (const [platform, device] of [['ios', 'iPhone 13'], ['android', 'Pixel 7']] as const) {
  for (const width of [320, 375, 390]) {
    test.describe(`TailAdmin ${platform} ${width}`, () => {
      test.use({
        userAgent: devices[device].userAgent,
        deviceScaleFactor: devices[device].deviceScaleFactor,
        isMobile: true,
        hasTouch: true,
        viewport: { width, height: 844 },
      });
      test('preserves the native phone list without overflow', async ({ page }) => {
        await page.addInitScript(() =>
          localStorage.setItem('vaadin-aura-theme', JSON.stringify({ s: 'brand-aura-tailadmin.css', p: {}, f: '' })));
        await page.goto('/sales-invoices');
        await expect(page.locator('.entity-list .mli').first()).toBeVisible();
        await expect.poll(() => page.evaluate(() =>
          document.documentElement.style.getPropertyValue('--btn-primary-bg').trim())).toBe('#575bf9');
        expect(await page.evaluate(() =>
          document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
        await page.evaluate(() => document.fonts.ready);
        await expect(page).toHaveScreenshot(`tailadmin-${platform}-${width}.png`, { animations: 'disabled' });
      });
    });
  }
}
