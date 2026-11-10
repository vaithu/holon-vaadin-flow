import { expect, test, type Locator, type Page } from '@playwright/test';

/**
 * Responsive behaviour of the in-house Dashboard component, verified on real viewport sizes.
 *
 * Expected columns mirror DashboardScenario.java (the single source of truth used by the views).
 * Breakpoints come from layout.css: sm 640, md 768, lg 1024, xl 1280, 2xl 1536.
 */

type Device = { name: string; width: number; height: number };

const DEVICES: Device[] = [
  { name: 'Phone', width: 390, height: 780 },
  { name: 'Large phone', width: 700, height: 900 },
  { name: 'Tablet', width: 820, height: 1000 },
  { name: 'Laptop', width: 1100, height: 800 },
  { name: 'Desktop', width: 1366, height: 860 },
  { name: 'Wide screen', width: 1600, height: 900 },
];

const TIERS = [
  { key: 'base', min: 0 },
  { key: 'sm', min: 640 },
  { key: 'md', min: 768 },
  { key: 'lg', min: 1024 },
  { key: 'xl', min: 1280 },
  { key: '2xl', min: 1536 },
] as const;

type Scenario = {
  title: string;
  route: string;
  /** Columns for base, sm, md, lg, xl, 2xl. */
  columns: [number, number, number, number, number, number];
  /** A colspan 1 / rowspan 1 widget used to measure the column width. */
  probe: string;
  /** Widgets whose colspan is never smaller than the column count (always full width). */
  alwaysFullWidth: string[];
};

const SCENARIOS: Scenario[] = [
  {
    title: 'Sales overview',
    route: 'dashboard-demo/sales',
    columns: [1, 1, 2, 3, 4, 4],
    probe: 'Channel mix',
    alwaysFullWidth: [],
  },
  {
    title: 'Operations',
    route: 'dashboard-demo/operations',
    columns: [1, 2, 2, 3, 6, 6],
    probe: 'Shift',
    alwaysFullWidth: ['Incidents'],
  },
  {
    title: 'Finance',
    route: 'dashboard-demo/finance',
    columns: [1, 1, 2, 2, 2, 2],
    probe: 'AR aging',
    alwaysFullWidth: ['Cash position', 'Close notes'],
  },
  {
    title: 'Editable layout',
    route: 'dashboard-demo/editable',
    columns: [1, 1, 2, 3, 4, 4],
    probe: 'Devices',
    alwaysFullWidth: [],
  },
];

function tierIndex(width: number): number {
  let index = 0;
  TIERS.forEach((tier, i) => {
    if (width >= tier.min) index = i;
  });
  return index;
}

function expectedColumns(scenario: Scenario, width: number): number {
  return scenario.columns[tierIndex(width)];
}

function widget(page: Page, title: string): Locator {
  return page.getByRole('region', { name: title, exact: true });
}

/** Box of the dashboard cell holding the widget, plus the grid's width and column gap. */
async function cellMetrics(region: Locator) {
  return region.evaluate((el) => {
    const cell = el.closest('.dashboard__cell') as HTMLElement;
    const grid = cell.parentElement as HTMLElement;
    const cellBox = cell.getBoundingClientRect();
    const gridStyle = getComputedStyle(grid);
    const gridWidth =
      grid.clientWidth - parseFloat(gridStyle.paddingLeft) - parseFloat(gridStyle.paddingRight);
    const gap = parseFloat(gridStyle.columnGap) || 0;
    return { width: cellBox.width, height: cellBox.height, top: cellBox.top, gridWidth, gap };
  });
}

/** Number of grid columns, derived from the rendered width of a colspan 1 cell. */
async function measuredColumns(region: Locator): Promise<number> {
  const m = await cellMetrics(region);
  return Math.round((m.gridWidth + m.gap) / (m.width + m.gap));
}

async function openScenario(page: Page, scenario: Scenario) {
  await page.goto(scenario.route);
  await expect(page.getByRole('heading', { level: 1, name: scenario.title })).toBeVisible();
  await expect(widget(page, scenario.probe)).toBeVisible();
}

// -------------------------------------------------------------------------
// Column matrix: every scenario on every device
// -------------------------------------------------------------------------

for (const device of DEVICES) {
  test.describe(`${device.name} (${device.width} × ${device.height})`, () => {
    test.use({ viewport: { width: device.width, height: device.height } });

    for (const scenario of SCENARIOS) {
      const columns = expectedColumns(scenario, device.width);
      const tier = TIERS[tierIndex(device.width)].key;

      test(`${scenario.title}: ${columns} column(s) at tier ${tier}`, async ({ page }) => {
        await openScenario(page, scenario);

        await test.step('breakpoint badge reports the active tier', async () => {
          const badge = page.getByRole('status');
          const text = await badge.evaluate((el) => (el as HTMLElement).innerText.trim());
          expect(text).toBe(
            `${tier} · ${TIERS[tierIndex(device.width)].min === 0 ? '< 640px' : `≥ ${TIERS[tierIndex(device.width)].min}px`} · ${columns} ${columns === 1 ? 'column' : 'columns'}`,
          );
        });

        await test.step('grid renders the expected number of columns', async () => {
          await expect.poll(() => measuredColumns(widget(page, scenario.probe))).toBe(columns);
        });

        await test.step('no horizontal page overflow', async () => {
          const overflow = await page.evaluate(
            () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
          );
          expect(overflow).toBeLessThanOrEqual(0);
        });

        for (const title of scenario.alwaysFullWidth) {
          await test.step(`"${title}" clamps to the full row`, async () => {
            const m = await cellMetrics(widget(page, title));
            expect(Math.abs(m.width - m.gridWidth)).toBeLessThanOrEqual(1);
          });
        }
      });
    }
  });
}

// -------------------------------------------------------------------------
// Scenario-specific layout rules
// -------------------------------------------------------------------------

test.describe('Sales: spans adapt to the column count', () => {
  test('phone: colspan 2 widgets clamp to the single column', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 780 });
    await openScenario(page, SCENARIOS[0]);
    for (const title of ['Revenue trend', 'Recent orders', 'Sales by region']) {
      const m = await cellMetrics(widget(page, title));
      expect(Math.abs(m.width - m.gridWidth), title).toBeLessThanOrEqual(1);
    }
  });

  test('desktop: "Revenue trend" spans 2 columns and 2 rows', async ({ page }) => {
    await page.setViewportSize({ width: 1366, height: 860 });
    await openScenario(page, SCENARIOS[0]);
    const kpi = await cellMetrics(widget(page, 'Channel mix'));
    const trend = await cellMetrics(widget(page, 'Revenue trend'));
    expect(Math.round((trend.width + kpi.gap) / (kpi.width + kpi.gap))).toBe(2);
    expect(trend.height).toBeGreaterThan(kpi.height * 1.5);
  });

  test('tablet: small widgets pair up below the full-row chart', async ({ page }) => {
    await page.setViewportSize({ width: 820, height: 1000 });
    await openScenario(page, SCENARIOS[0]);
    const trend = await cellMetrics(widget(page, 'Revenue trend'));
    const mix = await cellMetrics(widget(page, 'Channel mix'));
    const top = await cellMetrics(widget(page, 'Top products'));
    expect(Math.abs(trend.width - trend.gridWidth)).toBeLessThanOrEqual(1);
    expect(Math.abs(mix.top - top.top)).toBeLessThanOrEqual(1);
    expect(mix.top).toBeGreaterThan(trend.top);
  });

  test('KPI hero strip fills the row', async ({ page }) => {
    await page.setViewportSize({ width: 1366, height: 860 });
    await openScenario(page, SCENARIOS[0]);
    const strip = page.locator('.dashboard-widget .hstrip').first();
    await expect(strip).toContainText('New customers');
    const m = await cellMetrics(strip);
    expect(Math.abs(m.width - m.gridWidth)).toBeLessThanOrEqual(1);
  });

  test('wide grids scroll inside their widget, not the page', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 780 });
    await openScenario(page, SCENARIOS[0]);
    const region = widget(page, 'Recent orders');
    const grid = region.locator('vaadin-grid');
    await expect(grid).toBeVisible();
    const box = await grid.boundingBox();
    const regionBox = await region.boundingBox();
    expect(box!.x + box!.width).toBeLessThanOrEqual(regionBox!.x + regionBox!.width + 1);
    const pageOverflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
    expect(pageOverflow).toBeLessThanOrEqual(0);
  });
});

test.describe('Operations: sections keep their own grid', () => {
  test('large desktop: WIDE capacity and three small widgets share one row', async ({ page }) => {
    await page.setViewportSize({ width: 1366, height: 860 });
    await openScenario(page, SCENARIOS[1]);
    const section = page.getByRole('region', { name: 'Warehouse', exact: true });
    await expect(section).toBeVisible();
    const capacity = await cellMetrics(widget(page, 'Zone capacity'));
    const shift = await cellMetrics(widget(page, 'Shift'));
    expect(Math.round((capacity.width + shift.gap) / (shift.width + shift.gap))).toBe(3);
    const titles = ['Zone capacity', 'Shift', 'Waves', 'Dock doors'];
    const tops = await Promise.all(titles.map(async (t) => (await cellMetrics(widget(page, t))).top));
    for (const top of tops) expect(Math.abs(top - tops[0])).toBeLessThanOrEqual(1);
  });

  test('large phone: small widgets pair up in two columns', async ({ page }) => {
    await page.setViewportSize({ width: 700, height: 900 });
    await openScenario(page, SCENARIOS[1]);
    const a = await cellMetrics(widget(page, 'Shift'));
    const b = await cellMetrics(widget(page, 'Waves'));
    const c = await cellMetrics(widget(page, 'Dock doors'));
    expect(Math.abs(a.top - b.top)).toBeLessThanOrEqual(1);
    expect(c.top).toBeGreaterThan(a.top);
  });

  test('capacity bars expose accessible values', async ({ page }) => {
    await openScenario(page, SCENARIOS[1]);
    const bar = widget(page, 'Zone capacity').getByRole('progressbar', { name: 'Chilled' });
    await expect(bar).toHaveAttribute('aria-valuenow', '91');
  });
});

test.describe('Finance: reading layout capped at 2 columns', () => {
  test('tablet and up: "P&L summary" spans two rows', async ({ page }) => {
    await page.setViewportSize({ width: 1600, height: 900 });
    await openScenario(page, SCENARIOS[2]);
    const probe = await cellMetrics(widget(page, 'AR aging'));
    const pnl = await cellMetrics(widget(page, 'P&L summary'));
    expect(pnl.height).toBeGreaterThan(probe.height * 1.5);
    expect(await measuredColumns(widget(page, 'AR aging'))).toBe(2);
  });
});

// -------------------------------------------------------------------------
// Editable dashboard: toolbar actions, events and persistence
// -------------------------------------------------------------------------

test.describe('Editable layout', () => {
  test.use({ viewport: { width: 1366, height: 860 } });

  const log = (page: Page) => page.getByRole('log', { name: 'Layout events' });
  const toolbar = (page: Page, title: string) =>
    page.getByRole('toolbar', { name: title, exact: true });

  test.beforeEach(async ({ page }) => {
    await openScenario(page, SCENARIOS[3]);
    await page.getByRole('button', { name: 'Reset layout' }).click();
    await expect(log(page)).toContainText('Layout reset');
  });

  test('move forward reorders widgets and logs the event', async ({ page }) => {
    const before = await cellMetrics(widget(page, 'Top pages'));
    await toolbar(page, 'Top pages').getByRole('button', { name: 'Move forward' }).click();
    await expect(log(page)).toContainText('Moved “Top pages” to position 3 in dashboard (was 2');
    await expect
      .poll(async () => (await cellMetrics(widget(page, 'Top pages'))).width)
      .toBeCloseTo(before.width, 0);
    const devices = await cellMetrics(widget(page, 'Devices'));
    const pages = await cellMetrics(widget(page, 'Top pages'));
    expect(pages.top).toBeCloseTo(devices.top, 0);
    expect(await widget(page, 'Top pages').evaluate((el) => el.getBoundingClientRect().left)).toBeGreaterThan(
      await widget(page, 'Devices').evaluate((el) => el.getBoundingClientRect().left),
    );
  });

  test('increase width grows the widget by one column', async ({ page }) => {
    const before = await cellMetrics(widget(page, 'Devices'));
    await toolbar(page, 'Devices').getByRole('button', { name: 'Increase width' }).click();
    await expect(log(page)).toContainText('Resized “Devices” to 2 × 1');
    await expect
      .poll(async () => (await cellMetrics(widget(page, 'Devices'))).width)
      .toBeCloseTo(before.width * 2 + before.gap, 0);
  });

  test('width cannot exceed the column count', async ({ page }) => {
    const grow = toolbar(page, 'Traffic').getByRole('button', { name: 'Increase width' });
    await grow.click();
    await grow.click();
    await expect(log(page)).toContainText('Resized “Traffic” to 4 × 2');
    await expect(grow).toBeDisabled();
  });

  test('remove deletes the widget and survives a reload', async ({ page }) => {
    await toolbar(page, 'Tasks').getByRole('button', { name: 'Remove' }).click();
    await expect(log(page)).toContainText('Removed “Tasks”');
    await expect(widget(page, 'Tasks')).toHaveCount(0);

    await page.reload();
    await expect(widget(page, 'Top pages')).toBeVisible();
    await expect(widget(page, 'Tasks')).toHaveCount(0);
  });

  test('turning edit mode off hides every toolbar', async ({ page }) => {
    await expect(page.getByRole('toolbar')).not.toHaveCount(0);
    await page.getByRole('checkbox', { name: 'Edit layout' }).uncheck();
    await expect(page.getByRole('toolbar')).toHaveCount(0);
    await page.getByRole('checkbox', { name: 'Edit layout' }).check();
    await expect(toolbar(page, 'Top pages')).toBeVisible();
  });

  test('phone: toolbars stay usable on a single column', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 780 });
    await expect.poll(() => measuredColumns(widget(page, 'Devices'))).toBe(1);
    const grow = toolbar(page, 'Devices').getByRole('button', { name: 'Increase width' });
    await expect(grow).toBeVisible();
    const box = await grow.boundingBox();
    expect(box!.x + box!.width).toBeLessThanOrEqual(390);
    await toolbar(page, 'Traffic').getByRole('button', { name: 'Move backward' }).click();
    await expect(log(page)).toContainText('Moved “Traffic” to position 3 in dashboard (was 4');
  });

  test('drag and drop reorders widgets', async ({ page }) => {
    const source = widget(page, 'Releases').locator('xpath=ancestor::*[contains(@class,"dashboard__cell")][1]');
    const target = widget(page, 'On call').locator('xpath=ancestor::*[contains(@class,"dashboard__cell")][1]');
    await source.dragTo(target);
    await expect(log(page)).toContainText('Moved “Releases” to position 1 in Team (was 2');
  });
});

// -------------------------------------------------------------------------
// Launcher: iframe previews are real viewports, so media queries fire inside them
// -------------------------------------------------------------------------

test.describe('Demo launcher', () => {
  test.use({ viewport: { width: 1600, height: 1000 } });

  test('device preview renders the scenario at that device width', async ({ page }) => {
    await page.goto('dashboard-demo');
    await expect(page.getByRole('heading', { level: 1, name: 'Dashboard demo' })).toBeVisible();

    await page.getByRole('radio', { name: 'Phone', exact: true }).check();
    const phone = page.frameLocator('iframe[title="Sales overview on Phone"]');
    await expect(phone.getByRole('status')).toContainText('base');
    await expect(phone.getByRole('region', { name: 'Revenue trend', exact: true })).toBeVisible();

    await page.getByRole('radio', { name: 'Laptop', exact: true }).check();
    const laptop = page.frameLocator('iframe[title="Sales overview on Laptop"]');
    await expect(laptop.getByRole('status')).toContainText('3 columns');
  });

  test('"All sizes" shows one frame per device', async ({ page }) => {
    await page.goto('dashboard-demo');
    await page.getByRole('radio', { name: 'All sizes' }).check();
    for (const device of DEVICES) {
      await expect(page.locator(`iframe[title="Sales overview on ${device.name}"]`)).toBeVisible();
    }
  });
});

// -------------------------------------------------------------------------
// Visual regression (charts are canvas-based and masked)
// -------------------------------------------------------------------------

test.describe('Visual snapshots', () => {
  for (const device of DEVICES) {
    test(`Sales overview on ${device.name}`, async ({ page }) => {
      await page.setViewportSize({ width: device.width, height: device.height });
      await openScenario(page, SCENARIOS[0]);
      await expect(page).toHaveScreenshot(`sales-${device.width}.png`, {
        fullPage: true,
        mask: [page.locator('canvas')],
      });
    });
  }
});
