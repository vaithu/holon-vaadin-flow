import { expect, test, Page } from '@playwright/test';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

const sheetResources = resolve('..', 'iyen-core', 'src', 'main');
const sheetCss = readFileSync(resolve(sheetResources, 'resources', 'META-INF', 'resources', 'sheet.css'), 'utf8');
const sheetSource = readFileSync(resolve(sheetResources, 'java', 'com', 'iyensoft', 'vaadin', 'flow',
  'components', 'Sheet.java'), 'utf8');
const resizeScript = sheetSource.match(/JS_ENABLE_RESIZE = """([\s\S]*?)""";/)![1];
const sheetPlatforms = [
  {
    name: 'ios',
    userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1',
  },
  {
    name: 'android',
    userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36',
  },
] as const;

for (const side of ['left', 'right']) {
  test(`sheet sizing: ${side} supports viewport width, dragging and resize bounds`, async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.setContent(`<div class="sheet sheet--${side} sheet--open" style="--sheet-width:40vw">
      <div class="sheet__panel"><div class="sheet__resize-handle" data-min-width="256" data-max-width="720"></div></div>
    </div>`);
    await page.addStyleTag({ content: sheetCss });
    await page.evaluate(script => {
      const sheet = document.querySelector('.sheet')!;
      new Function('$0', '$1', '$2', script)(sheet, sheet.querySelector('.sheet__resize-handle'),
        sheet.querySelector('.sheet__panel'));
    }, resizeScript);
    const panel = page.locator('.sheet__panel');
    await expect.poll(async () => (await panel.boundingBox())!.width).toBe(512);

    const drag = async (delta: number) => {
      const box = (await page.locator('.sheet__resize-handle').boundingBox())!;
      const x = box.x + box.width / 2;
      const y = box.y + box.height / 2;
      await page.mouse.move(x, y);
      await page.mouse.down();
      await page.mouse.move(x + (side === 'left' ? delta : -delta), y, { steps: 4 });
      await page.mouse.up();
    };
    await drag(100);
    await expect.poll(async () => (await panel.boundingBox())!.width).toBe(612);
    await drag(300);
    await expect.poll(async () => (await panel.boundingBox())!.width).toBe(720);
    await drag(-600);
    await expect.poll(async () => (await panel.boundingBox())!.width).toBe(256);
    await page.locator('.sheet__resize-handle').evaluate(el => {
      (el as HTMLElement).dataset.maxWidth = '0';
    });
    await drag(1500);
    await expect.poll(async () => (await panel.boundingBox())!.width).toBe(1280);
    await page.locator('.sheet').evaluate(el => el.classList.add('sheet--standard', 'sheet--docked'));
    await expect.poll(async () => (await panel.boundingBox())!.width).toBe(1280);
    await page.locator('.sheet').evaluate(el => el.classList.remove('sheet--standard', 'sheet--docked'));

    await page.evaluate(() => {
      const sheet = document.querySelector<HTMLElement>('.sheet')!;
      sheet.style.setProperty('--sheet-width', '40vw');
      sheet.style.removeProperty('--sheet-resized-width');
    });
    await expect.poll(async () => (await panel.boundingBox())!.width).toBe(512);
    for (const width of [320, 375, 390]) {
      await page.setViewportSize({ width, height: 844 });
      await expect.poll(async () => (await panel.boundingBox())!.width).toBeCloseTo(width * 0.85, 1);
    }
  });
}

const openPriceSheet = async (page: Page) => {
  await page.goto('/jewellery-inventory-item?id=JW-1001');
  await page.locator('.entity-detail__footer').getByRole('button', { name: 'Price breakdown' }).click();
  const sheet = page.locator('.sheet--open');
  await expect(sheet).toHaveCount(1);
  return sheet;
};

for (const platform of sheetPlatforms) {
  test.describe(`RFQ edit sheet scrolls as one panel, ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
      userAgent: platform.userAgent,
    });

    for (const [width, height] of [[390, 844], [320, 640]] as const) {
      test(`${width}px`, async ({ page }) => {
        await page.setViewportSize({ width, height });
        await page.goto('/rfq-detail?id=1');
        await page.getByRole('button', { name: 'Edit', exact: true }).click();

        const sheet = page.locator('.sheet--open');
        const panel = sheet.locator('.sheet__panel');
        const header = sheet.locator('.sheet__header');
        const content = sheet.locator('.sheet__content');
        const footer = sheet.locator('.sheet__footer');
        await expect(sheet).toHaveCount(1);
        await expect.poll(() => panel.evaluate(element =>
          element.scrollHeight > element.clientHeight)).toBe(true);
        await expect(panel).toHaveCSS('overflow-y', 'auto');
        await expect(content).toHaveCSS('overflow-y', 'visible');
        await expect(header).toHaveCSS('position', 'static');
        await expect(footer).toHaveCSS('position', 'static');

        await panel.evaluate(element => element.scrollTo(0, element.scrollHeight));
        await expect.poll(() => panel.evaluate(element => element.scrollTop > 0)).toBe(true);
      });
    }
  });
}

const panelColors = (sheet: ReturnType<Page['locator']>) => sheet.evaluate(el => {
  const probe = document.createElement('div');
  probe.style.colorScheme = 'light';
  probe.style.background = 'var(--native-surface)';
  el.appendChild(probe);
  const expected = getComputedStyle(probe).backgroundColor;
  probe.remove();
  return { actual: getComputedStyle(el.querySelector('.sheet__panel')!).backgroundColor, expected };
});

for (const width of [320, 390]) {
  test.describe(`sheet look ${width}`, () => {
    test.use({ viewport: { width, height: 844 }, isMobile: true, hasTouch: true });

    test('mixed scheme keeps the sheet surface on the light content palette', async ({ page }) => {
      await page.goto('/jewellery-inventory-item?id=JW-1001');
      await page.evaluate(() => {
        const root = document.documentElement;
        root.setAttribute('data-color-scheme', 'mixed');
        root.style.colorScheme = 'dark';
        root.style.setProperty('--aura-content-color-scheme', 'light');
      });
      await page.locator('.entity-detail__footer').getByRole('button', { name: 'Price breakdown' }).click();
      const sheet = page.locator('.sheet--open');
      await expect(sheet).toHaveCount(1);
      const { actual, expected } = await panelColors(sheet);
      expect(actual).toBe(expected);
    });

    test('a modal bottom sheet requires explicit close even after swiping', async ({ page }) => {
      const sheet = await openPriceSheet(page);
      const handle = sheet.locator('.sheet__handle');
      const box = (await handle.boundingBox())!;
      const x = box.x + box.width / 2;
      const y = box.y + box.height / 2;
      await page.mouse.move(x, y);
      await page.mouse.down();
      await page.mouse.move(x, y + 20, { steps: 4 });
      await page.mouse.up();
      await expect(sheet).toHaveCount(1);
      await page.waitForTimeout(600);
      await page.mouse.move(x, y);
      await page.mouse.down();
      await page.mouse.move(x, y + 300, { steps: 8 });
      await page.mouse.up();
      await expect(sheet).toHaveCount(1);
      await sheet.getByRole('button', { name: 'Close', exact: true }).click();
      await expect(page.locator('.sheet--open')).toHaveCount(0);
    });
  });
}
