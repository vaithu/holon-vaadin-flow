import { test, expect, Page } from '@playwright/test';

const VIEWER = '#demo-pdf-viewer';

async function openViewer(page: Page) {
  await page.goto('/pdf-viewer');
  // The first visit downloads PDF.js from the CDN, which can take a moment.
  await expect(page.locator('#demo-pdf-state')).toContainText('Loaded 6 pages', { timeout: 60_000 });
  await expect(page.locator(`${VIEWER} .pdfViewer .page`)).toHaveCount(6);
  await expect(page.locator(`${VIEWER} .pdfViewer .page[data-page-number="1"] canvas`)).toBeVisible();
}

test.describe('PdfViewer', () => {

  test('renders the sample document and its thumbnails', async ({ page }) => {
    await openViewer(page);
    await expect(page.locator(`${VIEWER} .hpv-thumb`)).toHaveCount(6);
    await expect(page.locator(`${VIEWER} [data-id="pageCount"]`)).toContainText('6');
  });

  test('navigates pages from the toolbar and from the server', async ({ page }) => {
    await openViewer(page);

    await page.locator(`${VIEWER} [data-id="next"]`).click();
    await expect(page.locator('#demo-pdf-state')).toContainText('on page 2');

    await page.locator(`${VIEWER} [data-id="prev"]`).click();
    await expect(page.locator('#demo-pdf-state')).toContainText('on page 1');

    await page.locator('#server-last').click();
    await expect(page.locator('#demo-pdf-state')).toContainText('on page 6');
    await expect(page.locator(`${VIEWER} [data-id="pageInput"]`)).toHaveValue('6');
  });

  test('selects a page from the thumbnail sidebar', async ({ page }) => {
    await openViewer(page);
    await page.locator(`${VIEWER} .hpv-thumb`).nth(3).click();
    await expect(page.locator('#demo-pdf-state')).toContainText('on page 4');
  });

  test('zooms in and out', async ({ page }) => {
    await openViewer(page);
    const scaleOf = () => page.$eval(VIEWER, (el: any) => el._pdfViewer.currentScale);

    const initial = await scaleOf();
    await page.locator(`${VIEWER} [data-id="zoomIn"]`).click();
    await expect.poll(scaleOf).toBeGreaterThan(initial);

    const zoomed = await scaleOf();
    await page.locator('#server-zoom-out').click();
    await expect.poll(scaleOf).toBeLessThan(zoomed);
  });

  test('rotates the pages', async ({ page }) => {
    await openViewer(page);
    await page.locator('#server-rotate').click();
    await expect
      .poll(() => page.$eval(VIEWER, (el: any) => el._pdfViewer.pagesRotation))
      .toBe(90);
  });

  test('finds text and reports the match count', async ({ page }) => {
    await openViewer(page);

    await page.locator(`${VIEWER} [data-id="findToggle"]`).click();
    await page.locator(`${VIEWER} [data-id="findInput"]`).fill('MARKER-PAGE-4');
    await expect(page.locator(`${VIEWER} [data-id="findStatus"]`)).toContainText('of 1');
    await expect(page.locator('#demo-pdf-state')).toContainText('1 match(es)');

    // The find controller scrolls to the match, which lives on page 4.
    await expect
      .poll(() => page.$eval(VIEWER, (el: any) => el._pdfViewer.currentPageNumber))
      .toBe(4);
  });

  test('reports when a phrase is not present', async ({ page }) => {
    await openViewer(page);
    await page.locator(`${VIEWER} [data-id="findToggle"]`).click();
    await page.locator(`${VIEWER} [data-id="findInput"]`).fill('no-such-phrase-anywhere');
    await expect(page.locator(`${VIEWER} [data-id="findStatus"]`)).toContainText('not found');
  });

  test('switches annotation tools', async ({ page }) => {
    await openViewer(page);

    await page.locator(`${VIEWER} [data-id="editToggle"]`).click();
    await expect(page.locator(`${VIEWER} .hpv-editbar`)).toBeVisible();

    await page.locator(`${VIEWER} [data-id="toolInk"]`).click();
    await expect(page.locator(`${VIEWER} [data-id="toolInk"]`)).toHaveAttribute('aria-pressed', 'true');
    await expect(page.locator('#demo-pdf-state')).toContainText('INK');

    await page.locator('#server-tool-freetext').click();
    await expect(page.locator(`${VIEWER} [data-id="toolFreetext"]`)).toHaveAttribute('aria-pressed', 'true');
    await expect(page.locator('#demo-pdf-state')).toContainText('FREE_TEXT');
  });

  test('draws a freehand ink annotation', async ({ page }) => {
    await openViewer(page);
    await page.locator('#server-tool-ink').click();

    const layer = page.locator(`${VIEWER} .page[data-page-number="1"] .annotationEditorLayer`);
    await expect(layer).toBeVisible();
    await expect(page.locator(`${VIEWER} [data-id="undo"]`)).toBeDisabled();

    const box = (await layer.boundingBox())!;
    await page.mouse.move(box.x + 80, box.y + 80);
    await page.mouse.down();
    await page.mouse.move(box.x + 180, box.y + 120, { steps: 10 });
    await page.mouse.move(box.x + 260, box.y + 70, { steps: 10 });
    await page.mouse.up();

    // PDF.js renders ink strokes into its own draw layer and only commits the
    // editor when the user moves on, so assert on the recorded undo action.
    await expect(page.locator(`${VIEWER} [data-id="undo"]`)).toBeEnabled();

    // Leaving the tool commits the stroke; saving must then embed it as a real
    // PDF annotation, which the demo verifies server side with PDFBox.
    await page.locator('#server-tool-none').click();
    await page.locator('#server-save').click();
    await expect(page.locator('#demo-pdf-state')).toContainText('annotation(s) embedded', { timeout: 30_000 });
    await expect(page.locator('#demo-pdf-state')).not.toContainText('0 annotation(s)');
  });

  test('applies a predefined PAID stamp and saves it into the document', async ({ page }) => {
    await openViewer(page);

    await page.locator('#server-stamp-paid').click();
    await expect(page.locator(`${VIEWER} .annotationEditorLayer .stampEditor`)).toHaveCount(1, { timeout: 15_000 });
    await expect(page.locator(`${VIEWER} .annotationEditorLayer .stampEditor canvas, ${VIEWER} .annotationEditorLayer .stampEditor img`))
      .toBeVisible();

    await page.locator('#server-save').click();
    await expect(page.locator('#demo-pdf-state')).toContainText('annotation(s) embedded', { timeout: 30_000 });
    await expect(page.locator('#demo-pdf-state')).not.toContainText('0 annotation(s)');
  });

  test('undoes an annotation', async ({ page }) => {
    await openViewer(page);
    await page.locator('#server-stamp-paid').click();
    await expect(page.locator(`${VIEWER} .annotationEditorLayer .stampEditor`)).toHaveCount(1, { timeout: 15_000 });

    await page.locator('#server-undo').click();
    await expect(page.locator(`${VIEWER} .annotationEditorLayer .stampEditor`)).toHaveCount(0);
  });

  test('downloads the document', async ({ page }) => {
    await openViewer(page);
    const [download] = await Promise.all([
      page.waitForEvent('download'),
      page.locator('#server-download').click()
    ]);
    expect(download.suggestedFilename()).toBe('holon-sample.pdf');
  });

  test('does not log client-side errors while loading', async ({ page }) => {
    const errors: string[] = [];
    page.on('pageerror', (error) => errors.push(String(error)));
    page.on('console', (message) => {
      if (message.type() === 'error') {
        errors.push(message.text());
      }
    });
    await openViewer(page);
    expect(errors).toEqual([]);
  });

  test('loads the PDF.js assets from a configured base URL', async ({ page }) => {
    // Proves the self-hosting path end to end: a second, independent origin is
    // used instead of the built-in jsDelivr default. unpkg serves the very same
    // pdfjs-dist package, so it stands in for a locally hosted copy without
    // committing several megabytes of assets to the repository.
    const alternateBase = 'https://unpkg.com/pdfjs-dist@6.4.299';

    const requested: string[] = [];
    page.on('request', (request) => {
      const url = request.url();
      if (url.includes('pdfjs-dist')) {
        requested.push(url);
      }
    });

    await page.goto('/pdf-viewer');
    await expect(page.locator('#demo-pdf-state')).toContainText('Loaded 6 pages', { timeout: 60_000 });

    // Re-point the viewer, which must re-import the engine and reload the document.
    requested.length = 0;
    await page.locator(VIEWER).evaluate((element, base) => {
      (element as unknown as { pdfJsBaseUrl: string }).pdfJsBaseUrl = base;
    }, alternateBase);

    await expect(page.locator(`${VIEWER} .pdfViewer .page`)).toHaveCount(6, { timeout: 60_000 });
    await expect(page.locator(`${VIEWER} .pdfViewer .page[data-page-number="1"] canvas`)).toBeVisible();

    expect(requested.some((url) => url.startsWith(`${alternateBase}/build/pdf.min.mjs`))).toBe(true);
    expect(requested.every((url) => url.startsWith('https://unpkg.com/'))).toBe(true);
  });

});
