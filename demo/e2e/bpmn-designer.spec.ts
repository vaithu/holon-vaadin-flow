import { expect, test, type Page } from '@playwright/test';

/**
 * E2E coverage for the BpmnDesigner / BpmnViewer demo (/bpmn).
 *
 * Locator note: the rest of this suite uses accessible locators because Vaadin renders into
 * shadow DOM. bpmn-js does not — diagram-js renders plain light-DOM markup with no ARIA roles
 * and no accessible names, so `getByRole`/`getByLabel` have nothing to bind to. The stable
 * contract diagram-js exposes is its class names and `data-*` attributes, which is what the
 * palette and element assertions below use.
 */

/** The palette entries BpmnDesigner.setRestrictedPalette() is documented to leave visible. */
const RESTRICTED_PALETTE_ACTIONS = [
  'hand-tool',
  'lasso-tool',
  'space-tool',
  'global-connect-tool',
  'create.start-event',
  'create.end-event',
  'create.task',
  'create.exclusive-gateway',
  'create.participant-expanded',
].sort();

/** Reads the `data-action` of every palette entry inside one component. */
async function paletteActions(page: Page, componentIndex: number): Promise<string[]> {
  const designer = page.locator('iyen-bpmn-designer').nth(componentIndex);
  const entries = designer.locator('.djs-palette .entry');
  await expect(entries.first()).toBeVisible();
  return (await entries.evaluateAll((nodes) =>
    nodes.map((n) => n.getAttribute('data-action') ?? ''),
  )).filter((a) => a.length > 0);
}

test.describe('BPMN designer demo', () => {
  /** Console errors are collected per test so a silent client-side failure fails the run. */
  let consoleErrors: string[];

  test.beforeEach(async ({ page }, testInfo) => {
    // The first navigation of a fresh run is much slower than the ~1.5s a warm
    // one needs: JVM/JIT warm-up on the server, plus a cold browser cache having
    // to fetch the sizeable bpmn-js bundle that this page's five editors
    // (3 Modelers + 2 Viewers) share. Measured on a cold run this reached ~21s
    // and blew the 15s default expect timeout, flaking whichever test happened to
    // go first; warm, the same tests take 1.1-2.4s. That is start-up cost rather
    // than a product defect, so budget for it explicitly instead of leaving a
    // green run dependent on the server and browser cache already being warm.
    testInfo.setTimeout(120_000);

    consoleErrors = [];
    page.on('console', (msg) => {
      if (msg.type() === 'error' || msg.text().includes('[iyen-bpmn]')) {
        consoleErrors.push(`${msg.type()}: ${msg.text()}`);
      }
    });
    page.on('pageerror', (err) => consoleErrors.push(`pageerror: ${err.message}`));

    await page.goto('/bpmn');
    await expect(page.getByRole('heading', { name: 'BpmnDesigner & BpmnViewer' }))
      .toBeVisible({ timeout: 60_000 });
  });

  test('renders three designers and two viewers', async ({ page }) => {
    await expect(page.locator('iyen-bpmn-designer')).toHaveCount(3);
    await expect(page.locator('iyen-bpmn-viewer')).toHaveCount(2);
  });

  test('the designer renders a palette with creation entries', async ({ page }) => {
    const designer = page.locator('iyen-bpmn-designer').first();

    // The bpmn-js Modeler mounted and drew its palette.
    await expect(designer.locator('.djs-palette')).toBeVisible();

    const actions = await paletteActions(page, 0);

    // A Modeler palette, not a bare canvas: it can create the core BPMN element types.
    expect(actions).toContain('create.start-event');
    expect(actions).toContain('create.end-event');
    expect(actions).toContain('create.task');
    expect(actions).toContain('create.exclusive-gateway');

    // ...and offers the navigation tools.
    expect(actions).toContain('hand-tool');
    expect(actions).toContain('lasso-tool');
    expect(actions).toContain('space-tool');
    expect(actions).toContain('global-connect-tool');
  });

  test('the designer imported the sample diagram and painted its shapes', async ({ page }) => {
    const designer = page.locator('iyen-bpmn-designer').first();

    // Element ids come from SampleDiagrams.ORDER_APPROVAL.
    for (const id of ['StartEvent_1', 'Activity_Receive', 'Activity_Approve', 'Activity_Ship']) {
      await expect(designer.locator(`[data-element-id="${id}"]`)).toBeVisible();
    }

    // The label text is rendered, so the diagram is drawn rather than merely parsed.
    await expect(designer.locator('.djs-container').getByText('Approve order')).toBeVisible();
  });

  test('setRestrictedPalette() trims example 2 to the documented subset', async ({ page }) => {
    const fullPalette = await paletteActions(page, 0);
    const restricted = await paletteActions(page, 1);

    // This is the assertion that matters: setPaletteEntries() drives diagram-js internals
    // (palette._getProviders / provider.getPaletteEntries) inside a try/catch that degrades to
    // the FULL palette and only logs a warning. Comparing against example 1 is what
    // distinguishes "filtering worked" from "filtering silently did nothing".
    expect(restricted.length).toBeLessThan(fullPalette.length);
    expect([...new Set(restricted)].sort()).toEqual(RESTRICTED_PALETTE_ACTIONS);

    // Entries the full palette has and the restricted one must not.
    expect(fullPalette).toContain('create.data-object');
    expect(restricted).not.toContain('create.data-object');
    expect(restricted).not.toContain('create.subprocess-expanded');
  });

  test('the read-only viewer renders a diagram but no palette', async ({ page }) => {
    const viewer = page.locator('iyen-bpmn-viewer').first();
    await expect(viewer.locator('.djs-container')).toBeVisible();
    // NavigatedViewer has no modelling palette — that is the difference from the designer.
    await expect(viewer.locator('.djs-palette')).toHaveCount(0);
  });

  test('the bpmn.io attribution stays visible in the bottom-right of the canvas', async ({
    page,
  }) => {
    const designer = page.locator('iyen-bpmn-designer').first();
    const watermark = designer.locator('.bjs-powered-by');

    // Licence condition: the logo must be present and visible, not hidden or covered.
    await expect(watermark).toBeVisible();

    const logo = await watermark.boundingBox();
    const canvas = await designer.locator('.iyen-bpmn-canvas').boundingBox();
    expect(logo).not.toBeNull();
    expect(canvas).not.toBeNull();

    // Anchored to the bottom-right quadrant of our own container.
    expect(logo!.x).toBeGreaterThan(canvas!.x + canvas!.width / 2);
    expect(logo!.y).toBeGreaterThan(canvas!.y + canvas!.height / 2);
  });

  test('loads without client-side errors', async ({ page }) => {
    // Give every component's async import + import a chance to settle.
    await expect(page.locator('iyen-bpmn-viewer').last().locator('.djs-container')).toBeVisible();
    expect(consoleErrors).toEqual([]);
  });

  test('matches the designer visual baseline', async ({ page }) => {
    const designer = page.locator('iyen-bpmn-designer').first();
    await expect(designer.locator('.djs-palette')).toBeVisible();
    await expect(designer.locator('[data-element-id="Activity_Approve"]')).toBeVisible();

    await expect(designer).toHaveScreenshot('bpmn-designer-default.png', {
      animations: 'disabled',
      maxDiffPixelRatio: 0.01,
    });
  });
});



