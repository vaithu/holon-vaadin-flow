import { expect, test, Page, Locator } from '@playwright/test';

/**
 * Simple and advanced filter of the entity list toolbar (funnel button / gear > Advanced Search), driven through the
 * real dialog on the Quotations list. The quote numbers of all pages are compared with the expected set.
 */
test.use({ viewport: { width: 1440, height: 900 } });

async function pageRows(page: Page): Promise<string[][]> {
  await page.waitForTimeout(900);
  return page.locator('.entity-list__card vaadin-grid').first().evaluate((g: any) => {
    const cols = g.querySelectorAll('vaadin-grid-column, vaadin-grid-sort-column').length;
    const cells = [...g.querySelectorAll('vaadin-grid-cell-content')].map((c: any) => c.innerText.trim());
    const body = cells.slice(cols);
    const out: string[][] = [];
    // the grid recycles its row elements, so rows past the current size still hold the previous result
    const size = g._effectiveSize ?? g.size ?? body.length / cols;
    for (let i = 0; i + cols <= body.length && out.length < size; i += cols) if (body[i]) out.push(body.slice(i, i + cols));
    return out;
  });
}

/** Quote numbers of the whole result (page size 50), sorted. */
async function allQuotes(page: Page): Promise<string[]> {
  const size = page.locator('.page-size-selector__select').first();
  if ((await size.locator('input').inputValue()) !== '50') await pick(page, size, '50');
  return (await pageRows(page)).map(r => r[0]).sort();
}

async function open(page: Page, advanced: boolean) {
  await page.goto('/quotations', { waitUntil: 'domcontentloaded' });
  await page.locator('.grid-toolbar__filter').first().waitFor({ timeout: 60_000 });
  await page.waitForTimeout(2500);
  if (advanced) {
    await page.locator('.grid-toolbar__options').first().click();
    await page.getByText('Advanced Search').first().click();
  } else {
    await page.locator('.grid-toolbar__filter').first().click();
  }
  await page.locator('.filter-panel__row').first().waitFor();
}

async function pick(page: Page, combo: Locator, text: string) {
  await combo.locator('input').click();
  await combo.locator('input').fill(text);
  await page.getByRole('option', { name: text, exact: true }).first().click();
}

async function setRow(page: Page, i: number, r: { prop?: string; op?: string; value?: string; connector?: string; not?: boolean }) {
  const row = page.locator('.filter-panel__row').nth(i);
  if (r.not) await row.locator('.filter-panel__not').click();
  if (r.prop) await pick(page, row.locator('.filter-panel__prop-sel'), r.prop);
  if (r.op) await pick(page, row.locator('.filter-panel__op-sel'), r.op);
  if (r.value !== undefined) { const v = row.locator('.filter-panel__value-input input').first(); await v.fill(r.value); await v.press('Tab'); await page.waitForTimeout(300); }
  if (r.connector) await pick(page, row.locator('.filter-panel__connector'), r.connector);
}

async function addRow(page: Page) {
  await page.locator('.filter-panel__add').click();
  await page.waitForTimeout(300);
}

async function apply(page: Page) {
  await page.locator('.filter-panel__apply').click();
  await page.waitForTimeout(1200);
}

const q = (...n: number[]) => n.map(x => 'Q-2026-' + x).sort();
const ALL = q(1042, 1041, 1040, 1039, 1038, 1037, 1036, 1035, 1034, 1033, 1032, 1031, 1030, 1029);
// status: Sent 1042 1039 1035 1031 | Draft 1040 1034 1030 | Accepted 1041 1037 1033 | Rejected 1038 1032 | Expired 1036 1029
// owner:  Tomas 1039 1038 1035 1031 1029 | Elena 1042 1040 1036 1033 1030 | Maria 1041 1037 1034 1032
const SENT = [1042, 1039, 1035, 1031];
const TOMAS = [1039, 1038, 1035, 1031, 1029];

test.describe('simple filter (funnel button)', () => {
  test('no connectors, rows are combined with AND, clear all resets', async ({ page }) => {
    await open(page, false);
    await expect(page.locator('.filter-panel__connector:visible')).toHaveCount(0);
    await expect(page.locator('.filter-panel__not:visible')).toHaveCount(0);
    await setRow(page, 0, { prop: 'Status', op: 'Equals', value: 'Sent' });
    await apply(page);
    expect(await allQuotes(page)).toEqual(q(...SENT));

    await page.locator('.grid-toolbar__filter').first().click();
    await addRow(page);
    await setRow(page, 1, { prop: 'Owner', op: 'Equals', value: 'Tomas Brandt' });
    await apply(page);
    expect(await allQuotes(page)).toEqual(q(1039, 1035, 1031));

    await page.locator('.grid-toolbar__filter').first().click();
    await page.locator('.filter-panel__clear').click();
    await page.waitForTimeout(1000);
    expect(await allQuotes(page)).toEqual(ALL);
  });

  test('removing a row applies at once', async ({ page }) => {
    await open(page, false);
    await setRow(page, 0, { prop: 'Status', op: 'Equals', value: 'Sent' });
    await addRow(page);
    await setRow(page, 1, { prop: 'Owner', op: 'Equals', value: 'Tomas Brandt' });
    await apply(page);
    expect(await allQuotes(page)).toEqual(q(1039, 1035, 1031));
    await page.locator('.grid-toolbar__filter').first().click();
    await page.locator('.filter-panel__remove').nth(1).click();
    await page.waitForTimeout(1000);
    expect(await allQuotes(page)).toEqual(q(...SENT));
  });
});

/** Each case: first row Status = Sent with connector c1, second row Owner = Tomas Brandt. */
const CASES: [string, number[]][] = [
  ['And', [1039, 1035, 1031]],
  ['Or', [...SENT, 1038, 1029]],
  ['And Not', [1042]],
  ['Or Not', [1042, 1039, 1035, 1031, 1041, 1040, 1037, 1036, 1034, 1033, 1032, 1030]],
  ['Nand', ALL.map(x => +x.slice(-4)).filter(n => ![1039, 1035, 1031].includes(n))],
  ['Nor', [1041, 1040, 1037, 1036, 1034, 1033, 1032, 1030]],
  ['Xor', [1042, 1038, 1029]],
];

test.describe('advanced filter (gear > Advanced Search)', () => {
  for (const [connector, expected] of CASES) {
    test('Status = Sent  ' + connector.toUpperCase() + '  Owner = Tomas Brandt', async ({ page }) => {
      await open(page, true);
      await setRow(page, 0, { prop: 'Status', op: 'Equals', value: 'Sent' });
      await addRow(page);
      await setRow(page, 1, { prop: 'Owner', op: 'Equals', value: 'Tomas Brandt' });
      await setRow(page, 0, { connector }); // the connector joins row 1 to row 2, so it exists once row 2 does
      await apply(page);
      expect(await allQuotes(page)).toEqual(q(...expected));
    });
  }

  /** NOT negates a row's own condition, on any row, with any connector. */
  const NOT_CASES: { name: string; connector: string; not1: boolean; not2: boolean; expected: number[] }[] = [
    { name: 'NOT on a single row', connector: '', not1: true, not2: false, expected: [1041, 1040, 1038, 1037, 1036, 1034, 1033, 1032, 1030, 1029] },
    { name: 'NOT Sent AND Tomas', connector: 'And', not1: true, not2: false, expected: [1038, 1029] },
    { name: 'Sent AND NOT Tomas (same as AND NOT)', connector: 'And', not1: false, not2: true, expected: [1042] },
    { name: 'NOT Sent OR NOT Tomas', connector: 'Or', not1: true, not2: true, expected: ALL.map(x => +x.slice(-4)).filter(n => ![1039, 1035, 1031].includes(n)) },
    { name: 'NOT Sent AND NOT Tomas', connector: 'And', not1: true, not2: true, expected: [1041, 1040, 1037, 1036, 1034, 1033, 1032, 1030] },
    { name: 'NOT Sent XOR Tomas', connector: 'Xor', not1: true, not2: false, expected: [1041, 1040, 1037, 1036, 1034, 1033, 1032, 1030, 1039, 1035, 1031] },
    { name: 'NOT Sent AND NOT Tomas (via And Not)', connector: 'And Not', not1: true, not2: false, expected: [1041, 1040, 1037, 1036, 1034, 1033, 1032, 1030] },
  ];
  for (const c of NOT_CASES) {
    test('NOT toggle: ' + c.name, async ({ page }) => {
      await open(page, true);
      await setRow(page, 0, { prop: 'Status', op: 'Equals', value: 'Sent', not: c.not1 });
      if (c.connector) {
        await addRow(page);
        await setRow(page, 1, { prop: 'Owner', op: 'Equals', value: 'Tomas Brandt', not: c.not2 });
        await setRow(page, 0, { connector: c.connector });
      }
      await apply(page);
      expect(await allQuotes(page)).toEqual(q(...c.expected));
    });
  }

  test('NOT toggle shows its state and toggles back off', async ({ page }) => {
    await open(page, true);
    const not = page.locator('.filter-panel__not').first();
    await expect(not).toBeVisible();
    await expect(not).toHaveAttribute('aria-pressed', 'false');
    await not.click();
    await expect(not).toHaveAttribute('aria-pressed', 'true');
    await expect(not).toHaveClass(/filter-panel__not--on/);
    await not.click();
    await expect(not).toHaveAttribute('aria-pressed', 'false');
    await setRow(page, 0, { prop: 'Status', op: 'Equals', value: 'Sent' });
    await apply(page);
    expect(await allQuotes(page)).toEqual(q(...SENT)); // toggled on and off again: no negation
  });

  test('three rows are combined left to right: (Sent OR Draft) AND Owner = Elena', async ({ page }) => {
    await open(page, true);
    await setRow(page, 0, { prop: 'Status', op: 'Equals', value: 'Sent' });
    await addRow(page);
    await setRow(page, 1, { prop: 'Status', op: 'Equals', value: 'Draft' });
    await addRow(page);
    await setRow(page, 2, { prop: 'Owner', op: 'Equals', value: 'Elena Lindqvist' });
    await setRow(page, 0, { connector: 'Or' });
    await setRow(page, 1, { connector: 'And' });
    await apply(page);
    expect(await allQuotes(page)).toEqual(q(1042, 1040, 1030));
  });

  test('the last row shows no connector, and the funnel button goes back to the simple panel', async ({ page }) => {
    await open(page, true);
    await expect(page.locator('.filter-panel__connector:visible')).toHaveCount(0);
    await setRow(page, 0, { prop: 'Status', op: 'Equals', value: 'Sent' });
    await addRow(page);
    await expect(page.locator('.filter-panel__connector:visible')).toHaveCount(1);
    await page.getByRole('button', { name: 'Close' }).last().click();
    await page.waitForTimeout(500);
    await page.locator('.grid-toolbar__filter').first().click();
    await page.locator('.filter-panel__row').first().waitFor();
    await expect(page.locator('.filter-panel__connector:visible')).toHaveCount(0);
  });
});
