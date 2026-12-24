import { expect, test, type Page } from '@playwright/test';

/**
 * Native-look baselines for the phone customers list (EntityListBuilder).
 *
 * One screenshot per platform and colour scheme at 390x844. The platform comes from the user agent
 * (MobileNative sets <html data-platform>); dark follows the app's own theme="dark" switch.
 * Regenerate after an intended look change with:
 *   npx playwright test native-look-customers-list --update-snapshots
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';

const PLATFORMS = [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const;
const SCHEMES = ['light', 'dark'] as const;

async function openList(page: Page, scheme: (typeof SCHEMES)[number]) {
  for (let attempt = 0; attempt < 3; attempt += 1) {
    await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
    await expect(page.locator('body')).toBeVisible({ timeout: 30_000 });
    const bodyText = await page.locator('body').innerText();
    if (bodyText.includes('There was an exception while trying to navigate') && attempt < 2) {
      continue;
    }
    break;
  }
  await expect(page.locator('.entity-list')).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
  await page.evaluate((s) => {
    const html = document.documentElement;
    if (s === 'dark') {
      html.setAttribute('theme', 'dark');
    } else {
      html.removeAttribute('theme');
    }
  }, scheme);
  await page.waitForTimeout(600);
}

for (const platform of PLATFORMS) {
  test.describe(`customers list, phone, ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
      deviceScaleFactor: 2,
      userAgent: platform.userAgent,
    });

    for (const scheme of SCHEMES) {
      test(`matches the ${scheme} baseline`, async ({ page }, testInfo) => {
        testInfo.setTimeout(120_000);
        await openList(page, scheme);
        await expect(page).toHaveScreenshot(`customers-list-${platform.name}-${scheme}.png`, {
          animations: 'disabled',
          maxDiffPixelRatio: 0.01,
        });
      });
    }

    test('uses the platform create action and a page-filling paged list', async ({ page }) => {
      await openList(page, 'light');
      await expect(page.locator('html')).toHaveAttribute('data-platform', platform.name);

      // iOS: plus in the header; Android: floating button at this viewport size. Never both.
      const fab = page.locator('.entity-list > .fab');
      const add = page.locator('.entity-list .entity-list__add');
      if (platform.name === 'ios') {
        await expect(add).toBeVisible();
        await expect(fab).toBeHidden();
      } else {
        await expect(fab).toBeVisible();
        await expect(add).toBeHidden();
        const contentBottom = await page.locator('.entity-list__feed').evaluate(element => element.getBoundingClientRect().bottom);
        const fabTop = await fab.evaluate(element => element.getBoundingClientRect().top);
        expect(contentBottom).toBeLessThanOrEqual(fabTop);
      }

      // Bottom bar: the tab bar (Home, Customers, Orders) replaces the shell app bar, Customers is current.
      const tabs = page.locator('.bottom-tab-bar .bottom-tab-bar__tab');
      await expect(tabs).toHaveCount(5);
      await expect(page.locator('.bottom-tab-bar .bottom-tab-bar__tab[highlight]')).toHaveText('Customers');
      await expect(page.locator('vaadin-app-layout .material-app-bar')).toBeHidden();

      // Both platforms reach the app's SideNav from the header's menu button.
      const menu = page.locator('.entity-list vaadin-drawer-toggle');
      await expect(menu).toBeVisible();
      await menu.click();
      await expect(page.locator('vaadin-app-layout')).toHaveAttribute('drawer-opened', '');
      await expect(page.locator('.sidenav-host vaadin-side-nav-item[current]')
        .filter({ hasText: 'CRM Customers' })).toBeVisible();
      await page.locator('vaadin-app-layout').evaluate((el: any) => { el.drawerOpened = false; });

      // Count caption under the filter ("20 customers", uppercase on iOS by CSS).
      await expect(page.locator('.entity-list .entity-list__caption')).toHaveText(/^\d+ customers$/i);

      // The composed card feed keeps its search directly accessible on both platforms.
      const search = page.locator('.entity-list .grid-toolbar');
      await expect(search).toBeVisible();
      await expect(page.locator('.entity-list .entity-list__search-toggle')).toBeHidden();

      // Declared header actions remain accessible through one overflow control.
      await expect(page.locator('.entity-list .material-header__overflow')).toHaveAttribute('aria-label', 'More actions');

      // Desktop chrome must not leak onto the phone.
      await expect(page.locator('.entity-list .material-header__breadcrumb')).toBeHidden();

      // No pager on a phone: rows load in chunks while scrolling (the data is never read in full).
      await expect(page.locator('.entity-list .listing-footer')).toHaveCount(0);
      await expect(page.locator('.entity-list .pagination')).toHaveCount(0);
      await expect(page.locator('.entity-list .page-size-selector')).toHaveCount(0);

      // The ListingBundle's search field and its options (gear) button are both there.
      await expect(page.locator('.entity-list .grid-toolbar__search')).toBeVisible();
      await expect(page.locator('.entity-list .grid-toolbar__options')).toBeVisible();

      // The list fills the page: its bottom meets the tab bar.
      const geometry = await page.evaluate(() => {
        const grid = document.querySelector('.entity-list__feed')!.getBoundingClientRect();
        const tab = document.querySelector('.bottom-tab-bar')!.getBoundingClientRect();
        const fab = document.querySelector('.entity-list > .fab');
        return {
          gridHeight: grid.height,
          gridBottom: grid.bottom,
          fabTop: fab ? fab.getBoundingClientRect().top : tab.top,
          tabTop: tab.top,
        };
      });
      expect(geometry.gridHeight).toBeGreaterThan(300);
      if (platform.name === 'android') {
        expect(geometry.gridBottom).toBeLessThanOrEqual(geometry.fabTop);
        expect(geometry.fabTop).toBeLessThan(geometry.tabTop);
      } else {
        expect(Math.abs(geometry.gridBottom - geometry.tabTop)).toBeLessThanOrEqual(3);
      }

      // Overdue rows carry the exception tone.
      await page.getByRole('button', { name: 'Overdue', exact: true }).click();
      await expect(page.locator('.entity-list .entity-media-card__value--error').first()).toBeVisible();
    });
  });
}

for (const platform of PLATFORMS) {
  test.describe(`customers list scrolling, ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
      userAgent: platform.userAgent,
    });

    test('reaches the last record with bounded rendering and scrolling controls', async ({ page }) => {
      test.setTimeout(180_000);
      await openList(page, 'light');
      const total = Number(((await page.locator('.entity-list .entity-list__caption').innerText()).match(/\d+/) ?? ['0'])[0]);
      expect(total).toBeGreaterThan(10);
      const feed = page.locator('.entity-list__feed');
      const header = page.locator('.entity-list .material-header');
      const navigation = page.locator('.bottom-tab-bar');
      const navTop = (await navigation.boundingBox())!.y;
      const step = total > 200 ? 250 : 4;
      for (let index = 0; index < total; index += step) {
        // A jump at an unknown-size estimate boundary is clamped until its next server response grows the estimate.
        await expect.poll(async () => {
          await feed.evaluate((list: HTMLElement & { scrollToIndex(index: number): void }, i: number) =>
            list.scrollToIndex(i + 1), index);
          return feed.locator(`[data-record-index="${index}"]`).count();
        }).toBe(1);
        await feed.locator(`[data-record-index="${index}"]`).scrollIntoViewIfNeeded();
        await expect(feed.locator(`[data-record-index="${index}"]`)).toBeInViewport();
        expect(await feed.locator('.entity-list__row').count()).toBeLessThan(250);
      }
      await expect.poll(async () => {
        await feed.evaluate((list: HTMLElement & { scrollToIndex(index: number): void }, index: number) =>
          list.scrollToIndex(index), total);
        return feed.locator(`[data-record-index="${total - 1}"]`).count();
      }).toBe(1);
      await feed.locator(`[data-record-index="${total - 1}"]`).scrollIntoViewIfNeeded();
      const lastRecord = feed.locator(`[data-record-index="${total - 1}"]`);
      await expect(lastRecord).toBeInViewport();
      const lastRecordBottom = await lastRecord.evaluate(element => element.getBoundingClientRect().bottom);
      if (platform.name === 'android') {
        const fabTop = await page.locator('.entity-list > .fab').evaluate(element => element.getBoundingClientRect().top);
        expect(lastRecordBottom).toBeLessThanOrEqual(fabTop);
      } else {
        expect(lastRecordBottom).toBeLessThanOrEqual(navTop);
      }
      await expect(header).not.toBeInViewport();
      expect((await navigation.boundingBox())!.y).toBeCloseTo(navTop, 0);
      await feed.evaluate(element => element.scrollTop = 0);
      await expect(header).toBeInViewport();
    });
  });
}

// The phone look must hold wherever it is active, not only on a portrait touch phone: a short window and a narrow
// desktop window used to leave the shell navbar at the top (two top bars) and the page scrolling.
const WINDOWS = [
  { name: 'short landscape touch window', use: { viewport: { width: 528, height: 399 }, isMobile: true, hasTouch: true, userAgent: ANDROID_UA } },
  { name: 'narrow desktop window', use: { viewport: { width: 528, height: 399 } } },
] as const;

for (const win of WINDOWS) {
  test.describe(`customers list, ${win.name}`, () => {
    test.use(win.use as any);

    test('has one top bar, the tab bar at the bottom and no page scroll', async ({ page }) => {
      await openList(page, 'light');
      const layout = await page.evaluate(() => {
        const tab = document.querySelector('.bottom-tab-bar')!.getBoundingClientRect();
        const header = document.querySelector('.entity-list .material-header')!.getBoundingClientRect();
        const appBar = document.querySelector('.material-app-bar') as HTMLElement;
        return {
          tabBottom: Math.round(tab.bottom),
          viewport: window.innerHeight,
          headerTop: Math.round(header.top),
          appBarShown: getComputedStyle(appBar).display !== 'none',
          pageScroll: document.documentElement.scrollHeight - window.innerHeight,
        };
      });
      expect(Math.abs(layout.tabBottom - layout.viewport)).toBeLessThanOrEqual(1); // the bar's own hairline
      expect(layout.headerTop).toBe(0);
      expect(layout.appBarShown).toBe(false);
      expect(layout.pageScroll).toBeLessThanOrEqual(0);
    });
  });
}

for (const platform of PLATFORMS) {
  test.describe(`customer detail, phone, ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
      deviceScaleFactor: 2,
      userAgent: platform.userAgent,
    });

    async function openDetail(page: Page) {
      await page.goto('/crm-customers/5', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.entity-detail')).toBeVisible({ timeout: 30_000 });
      await page.waitForTimeout(800);
    }

    test('matches the light baseline', async ({ page }) => {
      await openDetail(page);
      await expect(page).toHaveScreenshot(`customer-detail-${platform.name}-light.png`, {
        animations: 'disabled',
        maxDiffPixelRatio: 0.01,
      });
    });

    test('is built from the shared components: hero, tiles, key/value sections, one tab bar', async ({ page }) => {
      await openDetail(page);
      // back link and the more menu in the top bar
      await expect(page.locator('.entity-detail__bar .entity-detail__back')).toBeVisible();
      await expect(page.locator('.entity-detail__more')).toBeVisible();
      // hero from the shared header: avatar, name, tags
      await expect(page.locator('.entity-detail .material-header vaadin-avatar')).toBeVisible();
      await expect(page.locator('.entity-detail .material-header__headline-slot')).not.toBeEmpty();
      // action tiles and grouped sections
      await expect(page.locator('.entity-detail__tile')).toHaveCount(1);
      await expect(page.locator('.entity-detail .iyen-panel')).toHaveCount(2);
      // values are right-aligned against the row edge
      const aligned = await page.evaluate(() => {
        const item = document.querySelector('.entity-detail .kv-item')!.getBoundingClientRect();
        const value = document.querySelector('.entity-detail .kv-value > span')!.getBoundingClientRect();
        return item.right - value.right;
      });
      expect(aligned).toBeLessThan(30);
      // only the shell tab bar, with Customers current; the old MobileDetail screen is gone
      await expect(page.locator('.bottom-tab-bar .bottom-tab-bar__tab[highlight]')).toHaveText('Customers');
      await expect(page.locator('.md-app, .md-tabbar')).toHaveCount(0);
    });

    // Where the list puts its content: reused to compare "arrived from the detail" with "opened directly".
    const listLayout = (page: Page) =>
      page.evaluate(() => {
        const rect = (sel: string) => {
          const b = document.querySelector(sel)!.getBoundingClientRect();
          return { left: Math.round(b.left), width: Math.round(b.width) };
        };
        return {
          list: rect('.entity-list'),
          title: rect('.entity-list .material-header__headline-slot h3'),
          grid: rect('.entity-list__feed'),
          caption: rect('.entity-list .entity-list__caption'),
        };
      });

    test('back navigates to the list: the address follows and the list looks as if opened directly', async ({ page }) => {
      await page.goto('/crm-customers', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
      await page.waitForTimeout(500);
      const direct = await listLayout(page);

      await openDetail(page);
      await expect(page).toHaveURL(/\/crm-customers\/\d+/);
      await page.locator('.entity-detail__back').click();

      await expect(page).toHaveURL(/\/crm-customers$/, { timeout: 30_000 });
      await expect(page.locator('.entity-list .entity-media-card').first()).toBeVisible({ timeout: 30_000 });
      await page.waitForTimeout(500);
      expect(await listLayout(page), 'list after back vs list opened directly').toEqual(direct);
    });
  });
}

for (const platform of PLATFORMS) {
  test.describe(`new customer form, phone, ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
      deviceScaleFactor: 2,
      userAgent: platform.userAgent,
    });

    async function openForm(page: Page) {
      await page.goto('/crm-customers-new', { waitUntil: 'domcontentloaded' });
      await expect(page.locator('.fsc').first()).toBeVisible({ timeout: 30_000 });
      await page.waitForTimeout(800);
    }

    test('matches the light baseline', async ({ page }) => {
      await openForm(page);
      await expect(page).toHaveScreenshot(`customer-form-${platform.name}-light.png`, {
        animations: 'disabled',
        maxDiffPixelRatio: 0.01,
      });
    });

    test('shows every step open and puts Discard / Save at the end of the content', async ({ page }) => {
      await openForm(page);

      // Back navigation in the header; every step stays open and visible, nothing collapses.
      await expect(page.locator('.ecf .ecf__back')).toBeVisible();
      await expect(page.locator('.fsc')).toHaveCount(4);
      const contents = page.locator('.fsc .panel-content');
      await expect(contents).toHaveCount(4);
      for (let i = 0; i < 4; i += 1) {
        await expect(contents.nth(i)).not.toHaveCSS('display', 'none');
      }
      await expect(page.locator('.fsc .material-header').first()).toBeVisible();

      // Discard / Save are not sticky: they sit in the flow after the last step, and once scrolled to
      // the end they are fully visible above the tab bar.
      const save = page.getByRole('button', { name: 'Save customer' }).last();
      await save.scrollIntoViewIfNeeded();
      const bars = await page.evaluate(() => {
        const sab = document.querySelector('.ecf > .sab')!;
        const steps = document.querySelectorAll('.ecf .fsc');
        const last = steps[steps.length - 1].getBoundingClientRect();
        const rect = sab.getBoundingClientRect();
        const tab = document.querySelector('.bottom-tab-bar')!.getBoundingClientRect();
        return {
          position: getComputedStyle(sab).position,
          afterLastStep: rect.top >= last.bottom - 1,
          clearOfTabBar: rect.bottom <= tab.top + 1,
        };
      });
      expect(bars.position).toBe('static');
      expect(bars.afterLastStep).toBe(true);
      expect(bars.clearOfTabBar).toBe(true);
      await expect(save).toBeVisible();
    });

    // Phone form fields must keep the desktop input styling: no grouped-row or hairline overrides.
    test('keeps desktop field styling', async ({ page }) => {
      await openForm(page);
      const field = page.locator('.entity-form-panel__body vaadin-text-field').first();
      await expect(field).toBeVisible();
      const styles = await field.evaluate((el) => {
        const host = getComputedStyle(el);
        const inputField = getComputedStyle(el.shadowRoot!.querySelector('[part="input-field"]')!);
        return { hostBorderBottom: host.borderBottomWidth, inputBackground: inputField.backgroundColor };
      });
      expect(styles.hostBorderBottom).toBe('0px');
      expect(styles.inputBackground).not.toBe('rgba(0, 0, 0, 0)');
    });
  });
}

test.describe('compact Android list viewport', () => {
  test.use({
    viewport: { width: 320, height: 640 },
    isMobile: true,
    hasTouch: true,
    userAgent: ANDROID_UA,
  });

  test('keeps the create action clear of customer cards', async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'light'));
    await page.goto('/crm-customers');
    const firstCard = page.locator('.entity-list .entity-media-card').first();
    await expect(firstCard).toBeVisible({ timeout: 30_000 });

    const fab = page.locator('.entity-list > .fab');
    await expect(fab).toBeVisible();
    await expect(page.locator('.entity-list .entity-list__add')).toBeHidden();
    await expect(firstCard).toBeInViewport();

    const geometry = await page.evaluate(() => {
      const card = document.querySelector('.entity-list .entity-media-card')!.getBoundingClientRect();
      const tab = document.querySelector('.bottom-tab-bar')!.getBoundingClientRect();
      const create = document.querySelector('.entity-list > .fab')!.getBoundingClientRect();
      return { cardBottom: card.bottom, cardTop: card.top, tabTop: tab.top, createBottom: create.bottom };
    });
    expect(geometry.cardBottom).toBeLessThan(geometry.tabTop);
    expect(geometry.createBottom).toBeLessThan(geometry.cardTop);
  });
});

test.describe('compact iOS list viewport', () => {
  test.use({
    viewport: { width: 320, height: 640 },
    isMobile: true,
    hasTouch: true,
    userAgent: IOS_UA,
  });

  test('keeps the first customer visible and the drawer reachable', async ({ page }) => {
    await page.addInitScript(() => localStorage.setItem('vaadin-theme', 'light'));
    await page.goto('/crm-customers');
    const firstCard = page.locator('.entity-list .entity-media-card').first();
    await expect(firstCard).toBeVisible({ timeout: 30_000 });

    await expect(page.locator('.entity-list .entity-list__add vaadin-button')).toBeVisible();
    await expect(page.locator('.entity-list > .fab')).toBeHidden();
    await expect(firstCard).toBeInViewport();
    await expect(page.locator('.entity-list vaadin-drawer-toggle')).toBeVisible();

    const geometry = await page.evaluate(() => {
      const card = document.querySelector('.entity-list .entity-media-card')!.getBoundingClientRect();
      const tab = document.querySelector('.bottom-tab-bar')!.getBoundingClientRect();
      return { cardBottom: card.bottom, tabTop: tab.top };
    });
    expect(geometry.cardBottom).toBeLessThan(geometry.tabTop);
  });
});
