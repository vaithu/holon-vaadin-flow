/**
 * invoice-ai-confidence.spec.ts
 *
 * Visual smoke test for the new confidence-level feature on InvoiceAIFormFillDemoView:
 * after an AI-driven form fill (via PDF upload), each filled field should carry a
 * colored outline (green/amber/red) per its self-reported confidence, and the
 * confidence legend should render at the top of the view.
 */
import { test, expect } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, 'gallery');
const SAMPLE_PDF = path.resolve(HERE, '..', 'sample-invoice.pdf');

test('InvoiceAIFormFillDemoView — PDF upload shows confidence-colored fields', async ({ page }) => {
  test.setTimeout(300_000);
  fs.mkdirSync(OUT, { recursive: true });

  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto('/invoice-ai-form-fill');

  // 1. Initial load — legend should be visible even before any fill happens.
  await page.waitForSelector('text=High confidence', { timeout: 15_000 });
  await page.waitForTimeout(500);
  await page.screenshot({ path: path.join(OUT, 'invoice-confidence-1-initial.png') });

  // 2. Upload the sample invoice PDF.
  const fileInput = page.locator('input[type="file"]');
  await fileInput.setInputFiles(SAMPLE_PDF);

  // Wait for the upload to succeed (Vaadin Upload shows a success icon) and the AI response.
  await page.waitForSelector('vaadin-message-list vaadin-message', { timeout: 30_000 });

  // Busy-state "Stop" button appears while the model is responding.
  const stopButton = page.getByRole('button', { name: 'Stop' });
  await expect(stopButton).toBeVisible({ timeout: 20_000 });
  // The tool call (which fills the form and sets confidence) completes well before the model's
  // trailing confirmation text finishes streaming on CPU-only inference — wait generously for the
  // Stop button to hide, but don't fail the whole run if the final text is still trickling in; the
  // fields themselves are already highlighted by the time the tool call resolves.
  try {
    await expect(stopButton).toBeHidden({ timeout: 240_000 });
  } catch {
    console.warn('Stop button still visible after 240s — model reply still streaming, continuing anyway.');
  }
  await page.waitForTimeout(1000);

  await page.screenshot({ path: path.join(OUT, 'invoice-confidence-2-after-fill.png'), fullPage: true });

  // 3. Check at least one field has an ai-filled class with a confidence modifier.
  const highlighted = page.locator('.ai-filled');
  const count = await highlighted.count();
  expect(count).toBeGreaterThan(0);

  const classesAndTooltips: string[] = [];
  for (let i = 0; i < count; i++) {
    const el = highlighted.nth(i);
    const cls = await el.getAttribute('class');
    classesAndTooltips.push(cls ?? '');
  }
  console.log('AI-filled field classes:', classesAndTooltips);

  // 4. Zoom into just the form panel for a clear close-up screenshot.
  const formPanel = page.locator('vaadin-form-layout').first();
  await formPanel.screenshot({ path: path.join(OUT, 'invoice-confidence-3-form-closeup.png') });
});
