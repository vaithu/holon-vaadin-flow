/**
 * demo-main-layout.spec.ts
 *
 * Screenshot generator for the real DemoMainLayout shell (MaterialAppBar navbar +
 * Aura-styled drawer).
 *
 * Also asserts the standard drawer width and that no legacy gradient is applied:
 *   - the drawer uses Aura's standard 225px width, and
 *   - no custom gradient is applied to the navigation host.
 */
import { test, expect } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, 'gallery');

test('DemoMainLayout renders the Aura shell', async ({ page }) => {
  fs.mkdirSync(OUT, { recursive: true });

  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto('/');
  await page.waitForSelector('vaadin-app-layout', { timeout: 30_000 });
  await page.waitForSelector('.sidenav-host', { timeout: 30_000 });
  // Let the fonts and the nav items settle before capturing.
  await page.waitForTimeout(1500);

  const info = await page.evaluate(() => {
    const al = document.querySelector('vaadin-app-layout')!;
    const drawer = al.shadowRoot!.querySelector('[part~="drawer"]') as HTMLElement;
    const host = document.querySelector('.sidenav-host') as HTMLElement;
    const ds = getComputedStyle(drawer);
    const hs = getComputedStyle(host);
    return {
      drawerWidth: ds.width,
      hostBackground: hs.backgroundImage,
    };
  });

  console.log('shell:', JSON.stringify(info, null, 2));

  expect(info.drawerWidth, 'drawer uses the Aura width').toBe('225px');
  expect(info.hostBackground, 'host has no custom gradient').toBe('none');

  await page.screenshot({ path: path.join(OUT, 'demo-main-layout.png') });
  await page
    .locator('.sidenav-host')
    .screenshot({ path: path.join(OUT, 'demo-main-layout-drawer.png') });
});

test('active group + avatar use Aura styling', async ({ page }) => {
  fs.mkdirSync(OUT, { recursive: true });

  await page.setViewportSize({ width: 1440, height: 900 });
  // Navigate straight to a nested route: its SideNavItem becomes [current] and
  // its enclosing group becomes the "parent of active child". Going by URL is
  // deterministic, unlike clicking through a collapsed group.
  await page.goto('/layout');
  await page.waitForSelector('.sidenav-host', { timeout: 30_000 });
  await page.waitForSelector('vaadin-side-nav-item[current]', { timeout: 30_000 });
  await page.waitForTimeout(1200);

  const nav = await page.evaluate(() => {
    const items = [...document.querySelectorAll('vaadin-side-nav-item')];
    const child = items.find((i) => i.hasAttribute('current'));
    if (!child) return { error: 'no current item' };
    const linkOf = (el: Element) =>
      getComputedStyle(el.shadowRoot!.querySelector('[part~="link"]')!);
    const c = linkOf(child);
    return {
      childCurrent: child.hasAttribute('current'),
      childColor: c.color,
      childBg: c.backgroundColor,
    };
  });

  console.log('nav:', JSON.stringify(nav, null, 2));

  expect(nav.childCurrent, 'route is marked as current').toBe(true);
  expect(nav.childColor, 'Aura supplies a computed active-item color')
    .toMatch(/^(rgb|oklch)\(/);
  expect(nav.childBg, 'Aura supplies a computed active-item background')
    .toMatch(/^(rgba?|oklch)\(/);

  // Avatar styling comes from Aura rather than a shell color preset.
  const avatar = await page.evaluate(() => {
    const a = document.querySelector('vaadin-avatar');
    if (!a) return { error: 'no avatar' };
    const s = getComputedStyle(a);
    return { background: s.backgroundColor, color: s.color };
  });
  console.log('avatar:', JSON.stringify(avatar));
  expect(avatar.background, 'Aura supplies the avatar background')
    .toMatch(/^(rgba?|oklch)\(/);
  expect(avatar.color, 'Aura supplies the avatar foreground')
    .toMatch(/^(rgb|oklch)\(/);

  await page
    .locator('.sidenav-host')
    .screenshot({ path: path.join(OUT, 'demo-drawer-active-group.png') });
  await page
    .locator('.material-app-bar')
    .screenshot({ path: path.join(OUT, 'demo-appbar.png') });
});
