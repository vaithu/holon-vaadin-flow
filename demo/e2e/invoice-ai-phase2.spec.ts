/**
 * invoice-ai-phase2.spec.ts
 *
 * Visual smoke test for Phase 2 enhancements on InvoiceAIFormFillDemoView:
 * low-confidence auto-focus, the audit log panel + JSON export, and the
 * duplicate-invoice warning on Save.
 */
import { test, expect } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, 'gallery');
const SAMPLE_PDF = path.resolve(HERE, '..', 'sample-invoice.pdf');
const SAMPLE_PDF_COPY = path.resolve(HERE, '..', 'sample-invoice-copy.pdf');

test('InvoiceAIFormFillDemoView — audit log, duplicate warning, low-confidence focus', async ({ page }) => {
  test.setTimeout(600_000);
  fs.mkdirSync(OUT, { recursive: true });

  await page.setViewportSize({ width: 1440, height: 1100 });
  await page.goto('/invoice-ai-form-fill');

  await page.waitForSelector('text=High confidence', { timeout: 15_000 });

  const fileInput = page.locator('input[type="file"]');
  await fileInput.setInputFiles(SAMPLE_PDF);
  await page.waitForSelector('vaadin-message-list vaadin-message', { timeout: 30_000 });

  const stopButton = page.getByRole('button', { name: 'Stop' });
  await expect(stopButton).toBeVisible({ timeout: 20_000 });
  try {
    await expect(stopButton).toBeHidden({ timeout: 240_000 });
  } catch {
    console.warn('Stop button still visible after 240s — continuing anyway.');
  }
  await page.waitForTimeout(1000);

  await page.screenshot({ path: path.join(OUT, 'invoice-phase2-0-after-fill.png'), fullPage: true });

  // 0. Low-confidence auto-focus: whichever ai-filled field has the *worst* reported confidence
  // (low > medium > high, by rank) should now hold focus — generic check that doesn't depend on
  // which confidence level this particular model run happened to report.
  const focusCheck = await page.evaluate(() => {
    const rank = { 'ai-confidence-low': 0, 'ai-confidence-medium': 1, 'ai-confidence-high': 2 };
    const filled = Array.from(document.querySelectorAll('.ai-filled'));
    if (filled.length === 0) {
      return { applicable: false };
    }
    const withRank = filled.map((el) => {
      const cls = Array.from(el.classList).find((c) => c in rank);
      return { el, rank: cls ? rank[cls] : 2 };
    });
    const lowestRank = Math.min(...withRank.map((w) => w.rank));
    if (lowestRank === 2) {
      // Every filled field is high-confidence (or unrated) — nothing "worse" to focus on.
      return { applicable: false };
    }
    const worst = withRank.filter((w) => w.rank === lowestRank).map((w) => w.el);
    const active = document.activeElement;
    // The focused element may be the vaadin field's internal <input>, not the host — walk up.
    let host = active;
    while (host && !host.classList?.contains('ai-filled')) {
      host = host.getRootNode()?.host ?? host.parentElement;
    }
    return { applicable: true, focusedIsWorst: worst.includes(host) };
  });
  console.log('Low-confidence focus check:', focusCheck);
  if (focusCheck.applicable) {
    expect(focusCheck.focusedIsWorst).toBe(true);
  } else {
    console.warn('No medium/low-confidence field reported this run — focus check skipped.');
  }

  // 0b. Edit-resets-confidence: manually editing a filled field should clear its AI highlight
  // (ai-filled / ai-confidence-* / ai-unverified classes all removed) since it's now human-verified.
  const supplierField = page.getByLabel('Supplier Name');
  const getHostClasses = async () => supplierField.evaluate((input) => {
    let host = input;
    while (host && host.tagName !== 'VAADIN-TEXT-FIELD') {
      host = host.getRootNode()?.host ?? host.parentElement;
    }
    return host ? host.className : '';
  });
  const classesBeforeEdit = await getHostClasses();
  console.log('Supplier field classes before manual edit:', classesBeforeEdit);
  expect(classesBeforeEdit).toContain('ai-filled');
  await supplierField.click();
  await supplierField.fill('Manually Edited Supplier Inc.');
  await supplierField.blur();
  await page.waitForTimeout(300);
  const classesAfterEdit = await getHostClasses();
  console.log('Supplier field classes after manual edit:', classesAfterEdit);
  expect(classesAfterEdit).not.toContain('ai-filled');

  // Restore the original AI-filled value so the later duplicate-detection check (which matches on
  // invoiceNumber + supplierName) still lines up with the second upload's extracted value.
  await supplierField.click();
  await supplierField.fill('Acme Robotics Supply Co.');
  await supplierField.blur();
  await page.waitForTimeout(300);

  // 1. Audit log: expand the Details panel and verify it lists the AI-driven field changes.
  await page.getByText('Audit log — every AI-driven field change this session').click();
  await page.waitForTimeout(500);
  const auditRows = page.locator('vaadin-grid-cell-content');
  const auditCellCount = await auditRows.count();
  console.log('Audit grid cell count:', auditCellCount);
  expect(auditCellCount).toBeGreaterThan(0);
  await page.screenshot({ path: path.join(OUT, 'invoice-phase2-1-audit-log.png'), fullPage: true });

  // 2. Export button should now be enabled.
  const exportButton = page.getByRole('button', { name: 'Export audit log (JSON)' });
  await expect(exportButton).toBeEnabled();
  const [download] = await Promise.all([
    page.waitForEvent('download'),
    exportButton.click(),
  ]);
  const downloadPath = path.join(OUT, 'invoice-audit-log-export.json');
  await download.saveAs(downloadPath);
  const exported = fs.readFileSync(downloadPath, 'utf-8');
  console.log('Exported audit log JSON:', exported.slice(0, 400));
  expect(exported).toContain('"property"');

  // 3. Save, then upload the *same invoice content* (different filename, so the browser still
  // fires a fresh change event) and save again to trigger the duplicate warning — duplicate
  // detection matches on invoiceNumber + supplierName, not filename.
  await page.getByRole('button', { name: 'Save' }).click();
  await page.waitForTimeout(500);

  const messagesBefore = await page.locator('vaadin-message-list vaadin-message').count();
  await fileInput.setInputFiles(SAMPLE_PDF_COPY);
  await page.waitForFunction(
    (before) => document.querySelectorAll('vaadin-message-list vaadin-message').length > before,
    messagesBefore,
    { timeout: 30_000 },
  );
  const processNext = page.getByRole('button', { name: 'Process next queued invoice' });
  if (await processNext.isEnabled().catch(() => false)) {
    await processNext.click();
  }
  await expect(stopButton).toBeVisible({ timeout: 20_000 });
  try {
    await expect(stopButton).toBeHidden({ timeout: 240_000 });
  } catch {
    console.warn('Stop button still visible after 240s — continuing anyway.');
  }
  await page.waitForTimeout(1000);
  await page.getByRole('button', { name: 'Save' }).click();

  const duplicateNotification = page.getByText('Possible duplicate', { exact: false });
  await expect(duplicateNotification).toBeVisible({ timeout: 5000 });
  await page.screenshot({ path: path.join(OUT, 'invoice-phase2-2-duplicate-warning.png'), fullPage: true });
});
