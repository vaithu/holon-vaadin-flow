import { expect, test, devices, type Page } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';

test.use({ ...devices['iPhone 14'] });

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, 'gallery');
const route = '/native-look-demo';

async function openDemo(page: Page) {
  for (let attempt = 0; attempt < 3; attempt += 1) {
    await page.goto(route, { waitUntil: 'domcontentloaded' });
    await expect(page.locator('body')).toBeVisible({ timeout: 30_000 });

    const bodyText = await page.locator('body').innerText();
    if (bodyText.includes('There was an exception while trying to navigate')) {
      if (attempt === 2) {
        throw new Error(bodyText);
      }
      continue;
    }

    await expect(page.locator('.native-look-demo')).toBeVisible({ timeout: 30_000 });
    await expect(page.locator('.customer-master-detail')).toBeVisible({ timeout: 30_000 });
    await expect(page.locator('.customer-section')).toHaveCount(3, { timeout: 30_000 });
    return;
  }
}

test('native look demo renders the phone pattern', async ({ page }) => {
  fs.mkdirSync(OUT, { recursive: true });

  await openDemo(page);
  await page.waitForTimeout(1200);

  const info = await page.evaluate(() => {
    const html = document.documentElement;
    const layout = document.querySelector('.nav-bottom') as HTMLElement | null;
    const title = document.querySelector('.app-page-title') as HTMLElement | null;
    const firstSection = document.querySelector('.customer-section') as HTMLElement | null;
    const group = document.querySelector('.native-group') as HTMLElement | null;
    const row = document.querySelector('.native-group .mli') as HTMLElement | null;
    const rowTwo = document.querySelectorAll('.native-group .mli')[1] as HTMLElement | undefined;
    const detailHeader = document.querySelector('.customer-detail-header') as HTMLElement | null;
    const form = document.querySelector('.customer-form-grid') as HTMLElement | null;

    return {
      platform: html.dataset.platform,
      layoutClasses: layout?.className ?? null,
      titleSize: title ? getComputedStyle(title).fontSize : null,
      sectionRadius: firstSection ? getComputedStyle(firstSection).borderRadius : null,
      groupRadius: group ? getComputedStyle(group).borderRadius : null,
      rowPosition: row ? getComputedStyle(row).position : null,
      rowTwoSeparator: rowTwo ? getComputedStyle(rowTwo, '::before').height : null,
      detailHeader: detailHeader ? getComputedStyle(detailHeader).display : null,
      formDisplay: form ? getComputedStyle(form).display : null,
      pageBackground: getComputedStyle(document.body).backgroundColor,
    };
  });

  console.log('native-look-demo:', JSON.stringify(info, null, 2));

  expect(info.platform, 'phone emulation sets the iOS platform token').toBe('ios');
  expect(info.layoutClasses, 'shell layout keeps the bottom-nav marker').toContain('nav-bottom');
  expect(info.titleSize, 'native page title scale').toBe('34px');
  expect(info.sectionRadius, 'section radius matches native grouping').toBe('10px');
  expect(info.groupRadius, 'group radius matches native grouping').toBe('10px');
  expect(info.rowPosition, 'row separator anchor is positioned').toBe('relative');
  expect(info.detailHeader, 'detail header uses native layout').toBe('grid');
  expect(info.formDisplay, 'form grid uses native layout').toBe('grid');
  expect(info.pageBackground, 'page background follows the native page token').not.toBe('rgba(0, 0, 0, 0)');

  await page.screenshot({ path: path.join(OUT, 'native-look-demo.png'), fullPage: true });
});



