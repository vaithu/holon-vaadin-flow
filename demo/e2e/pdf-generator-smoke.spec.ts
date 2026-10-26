import { test, expect } from '@playwright/test';

const HEADING = 'Generate a sample document';

const openView = async (page) => {
  await page.goto('/pdf-generator');
  await expect(page.getByText(HEADING)).toBeVisible({ timeout: 30000 });
  await page.waitForTimeout(1500);
};

const selectOption = async (page, selectId: string, name: RegExp) => {
  await page.locator(`#${selectId}`).click();
  await page.getByRole('option', { name }).click();
  await page.waitForTimeout(1000);
};

test('pdf generator view renders and downloads a PDF', async ({ page }) => {
  await openView(page);
  await page.screenshot({ path: 'target/pdf-generator-view.png', fullPage: true });

  const download = page.waitForEvent('download', { timeout: 30000 });
  await page.locator('#pdf-generator-download').click();
  const file = await download;
  expect(file.suggestedFilename()).toMatch(/^INV-/);
  await file.saveAs('target/demo-download.pdf');
});

test('tenant switch re-filters the template gallery', async ({ page }) => {
  await openView(page);

  // ACME allows bold, modern, classic
  await expect(page.locator('vaadin-radio-button')).toHaveCount(3);

  await selectOption(page, 'pdf-generator-tenant', /Lumen/);

  // Lumen allows minimal, modern only
  await expect(page.locator('vaadin-radio-button')).toHaveCount(2);

  await page.screenshot({ path: 'target/pdf-generator-lumen.png', fullPage: true });
});

test('every bundled document type renders through the same layouts', async ({ page }) => {
  await openView(page);

  for (const [label, prefix] of [
    ['Quotation', 'QUO'],
    ['Receipt', 'RCP'],
    ['Statement of account', 'STM'],
    ['Journal voucher', 'JV'],
    ['Dunning letter', 'DUN'],
    ['Trial balance', 'TB'],
    ['Tax summary', 'TAX']
  ] as const) {
    await selectOption(page, 'pdf-generator-doctype', new RegExp(`^${label}$`));

    const download = page.waitForEvent('download', { timeout: 30000 });
    await page.locator('#pdf-generator-download').click();
    const file = await download;
    expect(file.suggestedFilename()).toMatch(new RegExp(`^${prefix}-`));
    await file.saveAs(`target/demo-${prefix.toLowerCase()}.pdf`);
  }
});

test('template previews are tinted with the selected tenant accent', async ({ page }) => {
  const accentsOf = async () => {
    const sources = await page.locator('vaadin-radio-button img').evaluateAll((imgs) =>
      imgs.map((img) => atob((img as HTMLImageElement).src.split(',')[1]))
    );
    // the monochrome layout is theme-independent and declares no accent rule
    return sources
      .map((svg) => svg.match(/\.accent-bg \{ fill: (#[0-9a-f]{6}); \}/)?.[1])
      .filter((accent): accent is string => Boolean(accent));
  };

  await openView(page);

  const acmeAccents = await accentsOf();
  expect(acmeAccents.length).toBeGreaterThan(0);
  expect(new Set(acmeAccents)).toEqual(new Set(['#f58220']));

  await selectOption(page, 'pdf-generator-tenant', /Lumen/);

  const lumenAccents = await accentsOf();
  expect(lumenAccents.length).toBeGreaterThan(0);
  expect(new Set(lumenAccents)).toEqual(new Set(['#6366f1']));
});
