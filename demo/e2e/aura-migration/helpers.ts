import { Browser, BrowserContext, Page } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';
import { Scheme } from './routes';

const HERE = path.dirname(url.fileURLToPath(import.meta.url));

/** Phase output folder: PHASE=baseline (default) | phase1 | aura/phase3 ... */
export const PHASE = process.env.PHASE || 'baseline';
export const SHOT_ROOT = path.resolve(HERE, '..', 'screenshots', PHASE);

/** Console messages / requests we accept; each entry must explain itself. */
const ALLOWED: RegExp[] = [
  /favicon\.ico/,
  /\/VAADIN\/push/, // websocket/long-poll negotiation noise
  /sw\.js|manifest\.webmanifest/, // PWA assets are optional in dev mode
  /ERR_NETWORK_CHANGED/, // host OS switched network adapter (VPN/Wi-Fi) mid-run; not an app fault
];

export interface Problems {
  console: string[];
  failedRequests: string[];
}

export async function newScoped(browser: Browser, scheme: Scheme, width: number, height: number): Promise<{ ctx: BrowserContext; page: Page; problems: Problems }> {
  const ctx = await browser.newContext({ viewport: { width, height }, colorScheme: scheme, reducedMotion: 'reduce' });
  // The app restores its theme from localStorage('vaadin-theme') and sets theme="dark" on <html>.
  await ctx.addInitScript((s) => {
    try {
      localStorage.setItem('vaadin-theme', s);
    } catch {
      /* ignore */
    }
  }, scheme);
  const page = await ctx.newPage();
  const problems: Problems = { console: [], failedRequests: [] };
  const ok = (t: string) => ALLOWED.some((r) => r.test(t));
  page.on('console', (m) => {
    if (m.type() !== 'error') return;
    const t = `${m.text()} @ ${m.location().url}`;
    if (!ok(t)) problems.console.push(t);
  });
  page.on('pageerror', (e) => problems.console.push(`pageerror: ${e.message}`));
  page.on('requestfailed', (r) => {
    const t = `${r.method()} ${r.url()} ${r.failure()?.errorText}`;
    if (!ok(t) && !/net::ERR_ABORTED/.test(t)) problems.failedRequests.push(t);
  });
  page.on('response', (r) => {
    if (r.status() >= 400 && !ok(r.url())) problems.failedRequests.push(`${r.status()} ${r.url()}`);
  });
  return { ctx, page, problems };
}

export async function openRoute(page: Page, route: string, scheme: Scheme): Promise<void> {
  await page.goto(route, { waitUntil: 'domcontentloaded' });
  await page.locator('body').waitFor({ state: 'visible', timeout: 30_000 });
  // networkidle never settles with @Push; wait for the Flow client to finish its round-trips instead.
  await page
    .waitForFunction(() => {
      const c = (window as any).Vaadin?.Flow?.clients;
      return !!c && Object.values(c).length > 0 && Object.values(c).every((x: any) => !x.isActive?.());
    }, undefined, { timeout: 20_000 })
    .catch(() => undefined);
  if (scheme === 'dark') {
    // The theme toggle applies theme="dark" on attach; fall back to setting it directly for layout-less routes.
    await page.waitForTimeout(400);
    await page.evaluate(() => {
      const h = document.documentElement;
      if (!(h.getAttribute('theme') || '').includes('dark')) h.setAttribute('theme', 'dark');
      h.style.colorScheme = 'dark';
    });
  }
  await page.evaluate(() => (document as any).fonts?.ready);
  // Guard against screenshotting a blank page: require rendered text that stays unchanged for ~1s.
  await page.waitForFunction(() => {
    const w = window as any;
    const len = (document.body.innerText || '').trim().length;
    const stable = w.__ssLen === len && len > 20;
    w.__ssLen = len;
    return stable;
  }, undefined, { timeout: 30_000, polling: 500 });
  await page.waitForTimeout(500);
}

export async function shoot(page: Page, file: string): Promise<void> {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  await page.screenshot({ path: file, animations: 'disabled', caret: 'hide' });
}

export function shotPath(scheme: Scheme, widthName: string, name: string): string {
  return path.join(SHOT_ROOT, scheme, widthName, `${name}.png`);
}

export function formatProblems(p: Problems): string {
  return [...p.console.map((c) => `console: ${c}`), ...p.failedRequests.map((r) => `request: ${r}`)].join('\n');
}
