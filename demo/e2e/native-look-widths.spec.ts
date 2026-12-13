import { expect, test, type Page } from '@playwright/test';

/**
 * Layout invariants of the phone screens across real phone widths (small SE-class to Pro Max) on both platforms.
 * Screenshot baselines only prove one width; these checks catch what a single width hides:
 *   - nothing overflows horizontally,
 *   - content keeps the platform gutter (no stray side inset) at every width,
 *   - list rows keep their secondary line on one line, so a narrow row never turns into a 3-line block,
 *   - a filter control never clips its options (iOS segmented control only with up to 4 options),
 *   - cards of the detail and form screens start on the gutter.
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';

const PLATFORMS = [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const;
const WIDTHS = [320, 360, 375, 390, 414, 428];
const GUTTER = 16;

for (const platform of PLATFORMS) {
  test.describe(`form action menu, ${platform.name}`, () => {
    test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true,
      userAgent: platform.userAgent });

    test('one ellipsis opens the actual actions directly at every phone width', async ({ page }) => {
      await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'light'));
      await page.goto('/crm-customers-new');
      const trigger = page.getByRole('button', { name: 'More actions', exact: true });
      for (const width of [320, 375, 390, 428]) {
        await page.setViewportSize({ width, height: 844 });
        await page.reload();
        await expect(trigger).toBeVisible();
        await expect(trigger).toHaveCount(1);
        expect(await trigger.evaluate(button =>
          button.querySelector('vaadin-icon')?.getAttribute('icon'))).toBe('vaadin:ellipsis-v');
        await trigger.click();
        const save = page.getByRole('menuitem', { name: 'Save customer', exact: true });
        await expect(save).toBeVisible();
        await expect(page.getByRole('menuitem', { name: 'Discard', exact: true })).toBeVisible();
        await expect(page.getByRole('menuitem', { name: 'Save & add another', exact: true })).toBeVisible();
        await expect(page.getByRole('menuitem', { name: 'More actions', exact: true })).toHaveCount(0);
        await expect(page).toHaveScreenshot(`form-menu-${platform.name}-${width}.png`,
          { animations: 'disabled', maxDiffPixelRatio: 0.01 });
        await save.click();
        await expect(save).not.toBeVisible();
        await expect(page.getByRole('textbox', { name: 'Customer', exact: true })).toHaveAttribute('aria-invalid', 'true');
      }
      await page.setViewportSize({ width: 1440, height: 1000 });
      await expect(trigger).not.toBeVisible();
      await expect(page.getByRole('button', { name: 'Save & add another', exact: true }).first()).toBeVisible();
      await page.setViewportSize({ width: 390, height: 844 });
      await expect(trigger).toBeVisible();
      await trigger.click();
      await expect(page.getByRole('menuitem', { name: 'Save customer', exact: true })).toBeVisible();
    });
  });
}

async function settle(page: Page, width: number) {
  await page.setViewportSize({ width, height: 760 });
  await page.waitForTimeout(500);
}

function noHorizontalOverflow(page: Page) {
  return page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
}

for (const platform of PLATFORMS) {
  test.describe(`phone widths, ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 760 },
      isMobile: true,
      hasTouch: true,
      deviceScaleFactor: 2,
      userAgent: platform.userAgent,
    });

    test('list keeps its gutter, one-line rows and a filter that is never clipped', async ({ page }) => {
      await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
      for (const width of WIDTHS) {
        await settle(page, width);
        const where = `${platform.name} ${width}px`;
        expect(await noHorizontalOverflow(page), `${where}: horizontal overflow`).toBeLessThanOrEqual(0);

        const m = await page.evaluate(() => {
          const rect = (sel: string) => document.querySelector(sel)!.getBoundingClientRect();
          const title = rect('.entity-list .material-header__headline-slot h3');
          const list = rect('.entity-list');
          const metas = [...document.querySelectorAll('.entity-list .entity-media-card__metadata > span:first-child')].map((e) => {
            const el = e as HTMLElement;
            return { height: el.getBoundingClientRect().height, line: parseFloat(getComputedStyle(el).lineHeight) || 20 };
          });
          const group = document.querySelector('.entity-list .chip-group') as HTMLElement;
          const items = [...group.children] as HTMLElement[];
          const groupStyle = getComputedStyle(group);
          const segmented = groupStyle.backgroundColor !== 'rgba(0, 0, 0, 0)' && groupStyle.borderRadius !== '0px';
          return {
            listLeft: Math.round(list.left),
            listWidth: Math.round(list.width),
            innerWidth: window.innerWidth,
            titleLeft: Math.round(title.left),
            wrapped: metas.filter((x) => x.height > x.line * 1.6).length,
            options: items.length,
            segmented,
          };
        });
        expect(m.listLeft, `${where}: list starts at the screen edge`).toBe(0);
        expect(m.listWidth, `${where}: list spans the screen`).toBe(m.innerWidth);
        expect(m.titleLeft, `${where}: title follows the Android drawer control or iOS gutter`)
          .toBe(platform.name === 'android' ? 76 : GUTTER);
        expect(m.wrapped, `${where}: rows with a wrapped secondary line`).toBe(0);
        if (m.segmented) {
          expect(m.options, `${where}: segmented control with too many options`).toBeLessThanOrEqual(4);
        }
      }
    });

    // Component stylesheets load lazily with their view, so the cascade order depends on the path the user took.
    // Every screen must look the same whether it is opened directly or reached through other screens.
    test('every screen looks the same however it is reached', async ({ page }, testInfo) => {
      testInfo.setTimeout(240_000); // many page loads and navigations in one test
      const measure = {
        list: () =>
          page.evaluate(() => {
            const r = (s: string) => { const b = document.querySelector(s)!.getBoundingClientRect(); return [Math.round(b.left), Math.round(b.width)]; };
            return { list: r('.entity-list'), title: r('.entity-list .material-header__headline-slot h3'), grid: r('.entity-list__feed') };
          }),
        detail: () =>
          page.evaluate(() => {
            const r = (s: string) => { const b = document.querySelector(s)!.getBoundingClientRect(); return [Math.round(b.left), Math.round(b.width)]; };
            return { detail: r('.entity-detail'), bar: r('.entity-detail__bar'), tiles: r('.entity-detail__tiles'), card: r('.entity-detail .iyen-panel .panel-content') };
          }),
        form: () =>
          page.evaluate(() => {
            const r = (s: string) => { const b = document.querySelector(s)!.getBoundingClientRect(); return [Math.round(b.left), Math.round(b.width)]; };
            return { ecf: r('.ecf'), header: r('.ecf > .material-header'), card: r('.fsc > .panel-content'), bar: r('.ecf > .sab') };
          }),
      };
      const ready = {
        list: '.entity-list .entity-media-card',
        detail: '.entity-detail',
        form: '.fsc',
      };
      const open = async (route: string, screen: keyof typeof ready) => {
        await page.goto(route, { waitUntil: 'domcontentloaded' });
        await expect(page.locator(ready[screen]).first()).toBeVisible({ timeout: 30_000 });
        await page.waitForTimeout(500);
      };
      // reach a screen by clicking through the app (no reload), like a user would
      const through = async (screen: keyof typeof ready, via: string[]) => {
        await open('/crm-customers', 'list');
        for (const step of via) {
          if (step === 'row') {
            await page.locator('.entity-list .entity-media-card').first().click();
            await expect(page.locator('.entity-detail')).toBeVisible({ timeout: 30_000 });
          } else if (step === 'back') {
            await page.locator('.entity-detail__back').click();
            await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
          } else if (step === 'new') {
            const create = page.locator(platform.name === 'ios' ? '.entity-list__add vaadin-button' : '.entity-list > .fab');
            await create.click();
            await expect(page.locator('.fsc').first()).toBeVisible({ timeout: 30_000 });
          } else if (step === 'discard-back') {
            await page.locator('.ecf .ecf__back').click();
            // the unsaved-changes guard asks first; confirm it
            const leave = page.getByRole('button', { name: 'Leave anyway' });
            await leave.click({ timeout: 3_000 }).catch(() => undefined);
            await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
          }
          await page.waitForTimeout(500);
        }
        await expect(page.locator(ready[screen]).first()).toBeVisible();
      };

      await open('/crm-customers', 'list');
      const list = await measure.list();
      await open('/crm-customer-detail?id=5', 'detail');
      const detail = await measure.detail();
      await open('/crm-customers-new', 'form');
      const form = await measure.form();

      await through('list', ['row', 'back']);
      expect(await measure.list(), 'list after detail').toEqual(list);
      await through('list', ['new', 'discard-back']);
      expect(await measure.list(), 'list after the form').toEqual(list);
      await through('detail', ['row']);
      expect(await measure.detail(), 'detail reached from the list').toEqual(detail);
      await through('form', ['new']);
      expect(await measure.form(), 'form reached from the list').toEqual(form);
      await through('detail', ['new', 'discard-back', 'row']);
      expect(await measure.detail(), 'detail reached after the form').toEqual(detail);
      await through('form', ['row', 'back', 'new']);
      expect(await measure.form(), 'form reached after the detail').toEqual(form);
    });

    test('detail keeps its gutter and cards start on it', async ({ page }) => {
      await page.goto('/crm-customer-detail?id=5', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.entity-detail')).toBeVisible({ timeout: 30_000 });
      for (const width of WIDTHS) {
        await settle(page, width);
        const where = `${platform.name} ${width}px`;
        expect(await noHorizontalOverflow(page), `${where}: horizontal overflow`).toBeLessThanOrEqual(0);
        const m = await page.evaluate(() => {
          const detail = document.querySelector('.entity-detail')!.getBoundingClientRect();
          const tiles = document.querySelector('.entity-detail__tiles')!;
          const first = tiles.firstElementChild!.getBoundingClientRect();
          const last = tiles.lastElementChild!.getBoundingClientRect();
          const row = document.querySelector('.entity-detail .kv-item')!.getBoundingClientRect();
          return {
            detailLeft: Math.round(detail.left),
            tileLeft: Math.round(first.left),
            tileRightGap: Math.round(window.innerWidth - last.right),
            rowTextLeft: Math.round(row.left),
          };
        });
        expect(m.detailLeft, `${where}: detail starts at the screen edge`).toBe(0);
        expect(m.tileLeft, `${where}: tiles start on the gutter`).toBe(GUTTER);
        expect(m.tileRightGap, `${where}: tiles end on the gutter`).toBe(GUTTER);
      }
    });

    test('form keeps its gutter and every step card starts on it', async ({ page }) => {
      await page.goto('/crm-customers-new', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.fsc').first()).toBeVisible({ timeout: 30_000 });
      for (const width of WIDTHS) {
        await settle(page, width);
        const where = `${platform.name} ${width}px`;
        expect(await noHorizontalOverflow(page), `${where}: horizontal overflow`).toBeLessThanOrEqual(0);
        const form = await page.locator('.ecf').evaluate(element => {
          const body = element.querySelector<HTMLElement>('.d-body')!;
          return {
            sectioned: !element.classList.contains('ecf--cards'),
            surfaceLeft: Math.round(body.getBoundingClientRect().left),
            surfaceRight: Math.round(window.innerWidth - body.getBoundingClientRect().right),
            border: parseFloat(getComputedStyle(body).borderLeftWidth),
            lefts: Array.from(element.querySelectorAll('.fsc'),
              step => Math.round(step.getBoundingClientRect().left)),
          };
        });
        if (form.sectioned) {
          expect(form.surfaceLeft, `${where}: grouped surface starts on the gutter`).toBe(GUTTER);
          expect(form.surfaceRight, `${where}: grouped surface ends on the gutter`).toBe(GUTTER);
        }
        const stepLeft = GUTTER + (form.sectioned ? form.border : 0);
        expect(form.lefts, `${where}: steps have no extra inset`).toEqual(form.lefts.map(() => stepLeft));
        const bar = await page.evaluate(() => {
          const b = document.querySelector('.ecf > .sab')!.getBoundingClientRect();
          return { left: Math.round(b.left), width: Math.round(b.width), innerWidth: window.innerWidth };
        });
        expect(bar.left, `${where}: action bar starts at the edge`).toBe(0);
        expect(bar.width, `${where}: action bar spans the screen`).toBe(bar.innerWidth);
      }
    });
  });
}
