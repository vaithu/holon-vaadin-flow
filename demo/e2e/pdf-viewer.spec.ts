import { test, expect, Page } from '@playwright/test';

const VIEWER = '#demo-pdf-viewer';

async function openViewer(page: Page) {
  await page.goto('/pdf-viewer');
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

  test('scrolls the selected page to the top of the viewer', async ({ page }) => {
    await openViewer(page);

    // Pick a page far enough down that the thumbnail itself needs scrolling:
    // the browser must scroll the thumbnail rail, never the viewer host, or
    // the chosen page would be dragged out of view.
    await page.locator(`${VIEWER} .hpv-thumb`).nth(4).click();
    await expect(page.locator('#demo-pdf-state')).toContainText('on page 5');

    const geometry = await page.$eval(VIEWER, (el: any) => {
      const viewer = el._pdfViewer;
      const pageDiv = viewer._pages[viewer.currentPageNumber - 1].div;
      return {
        hostScrollTop: Math.round(el.scrollTop),
        // The scroll container must fit inside the host, otherwise part of the
        // document lives in a hidden overflow area the user can never reach.
        hostClientHeight: el.clientHeight,
        containerHeight: viewer.container.clientHeight,
        // Distance between the top of the chosen page's content and the top of
        // the area the user can actually see. PDF.js aligns the page content,
        // leaving its transparent spacing border just above the fold.
        offsetFromTop: Math.round(
          pageDiv.getBoundingClientRect().top + pageDiv.clientTop
          - viewer.container.getBoundingClientRect().top),
      };
    });

    expect(geometry.hostScrollTop).toBe(0);
    expect(geometry.containerHeight).toBeLessThanOrEqual(geometry.hostClientHeight);
    expect(geometry.offsetFromTop).toBeGreaterThanOrEqual(-2);
    expect(geometry.offsetFromTop).toBeLessThanOrEqual(2);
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

    // The showcase page is long, so make sure the page is actually in the viewport
    // before synthesising pointer events at its coordinates.
    await layer.scrollIntoViewIfNeeded();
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

  test('loads the PDF.js assets from the application itself, not a CDN', async ({ page }) => {
    // The whole point of self-hosting: no third party is contacted to render a document.
    const external: string[] = [];
    const selfHosted: string[] = [];
    page.on('request', (request) => {
      const url = request.url();
      if (/pdfjs|pdf\.min\.mjs|pdf\.worker|pdf_viewer/i.test(url)) {
        (url.startsWith('http://localhost:') ? selfHosted : external).push(url);
      }
    });

    await openViewer(page);

    expect(external).toEqual([]);
    expect(selfHosted.some((url) => url.includes('/pdfjs/build/pdf.min.mjs'))).toBe(true);
    expect(selfHosted.some((url) => url.includes('/pdfjs/web/pdf_viewer.mjs'))).toBe(true);
  });

  test('can be pointed at an external base URL when a deployment wants one', async ({ page }) => {
    // Proves the override path still works, using the public CDN build of the pinned version.
    const cdnRequests: string[] = [];
    page.on('request', (request) => {
      if (request.url().includes('cdn.jsdelivr.net')) {
        cdnRequests.push(request.url());
      }
    });

    await openViewer(page);

    await page.locator(VIEWER).evaluate((element) => {
      (element as unknown as { pdfJsBaseUrl: string }).pdfJsBaseUrl = 'cdn';
    });

    await expect(page.locator(`${VIEWER} .pdfViewer .page`)).toHaveCount(6, { timeout: 60_000 });
    await expect(page.locator(`${VIEWER} .pdfViewer .page[data-page-number="1"] canvas`)).toBeVisible();
    expect(cdnRequests.some((url) => url.includes('/build/pdf.min.mjs'))).toBe(true);
  });

});
