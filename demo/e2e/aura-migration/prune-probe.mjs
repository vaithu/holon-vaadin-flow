// Non-destructive CSS prune probe. Nothing in src/ is modified or deleted.
//
// For every stylesheet shipped by core / iyen-core / demo it blocks that one file at request time,
// reloads a sample of the routes that request it, and pixel-compares four screenshots
// (light 1280, light 390, dark 390, dark 1280) against an unblocked baseline of the same route.
//
//   node e2e/aura-migration/prune-probe.mjs probe     (long; resumable, writes prune-probe.json)
//   node e2e/aura-migration/prune-probe.mjs report    (writes docs/aura-migration/prune-candidates.md)
//
// Env: BASE (default http://localhost:8080), SAMPLE (routes per file, default 3), WORKERS (default 3),
//      ROUTES (comma list, restrict the crawl), FILES (comma list, restrict the files probed).
import { chromium } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';
import { createRequire } from 'module';

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, '../../..');
const DEMO = path.join(ROOT, 'demo');
const require = createRequire(import.meta.url);
const { PNG } = require(path.join(DEMO, 'node_modules/playwright-core/lib/utilsBundle.js'));

const BASE = process.env.BASE || 'http://localhost:8080';
const SAMPLE = Number(process.env.SAMPLE || 3);
const WORKERS = Number(process.env.WORKERS || 3);
const OUT_JSON = path.join(ROOT, 'docs/aura-migration/prune-probe.json');
const OUT_MD = path.join(ROOT, 'docs/aura-migration/prune-candidates.md');

// Token / foundation files: blocking them breaks everything by definition, so they are not candidates.
const FOUNDATION = new Set(['brand-aura-lime.css', 'vaadin-shell-theme.css', 'app-shell.css']);
const PIXEL_THRESHOLD = 16; // per-channel difference that counts as a changed pixel
const MIN_RATIO = 0.0005; // 0.05% of the viewport

function walk(dir, ext, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (e.name === 'node_modules' || e.name === 'target') continue;
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, ext, out);
    else if (e.name.endsWith(ext)) out.push(p);
  }
  return out;
}

function inventory() {
  const files = {};
  for (const m of ['core', 'iyen-core', 'demo']) {
    for (const f of walk(path.join(ROOT, m, 'src'), '.css')) {
      if (f.includes(`${path.sep}aura${path.sep}`)) continue;
      const name = path.basename(f);
      files[name] ??= { name, module: m, path: path.relative(ROOT, f).replace(/\\/g, '/'), kb: +(fs.statSync(f).size / 1024).toFixed(1) };
    }
  }
  return files;
}

function javaRefs(names) {
  const refs = Object.fromEntries(names.map((n) => [n, []]));
  for (const m of ['core', 'iyen-core', 'demo', 'chat', 'calendar', 'ai-assistant']) {
    for (const f of walk(path.join(ROOT, m, 'src'), '.java')) {
      const src = fs.readFileSync(f, 'utf8');
      for (const n of names) if (src.includes(n)) refs[n].push(path.basename(f, '.java'));
    }
  }
  return refs;
}

function discoverRoutes() {
  const set = new Set();
  const re = /@Route\(\s*(?:value\s*=\s*)?"([^"]*)"/g;
  for (const f of walk(path.join(DEMO, 'src/main/java'), '.java')) {
    for (const m of fs.readFileSync(f, 'utf8').matchAll(re)) {
      const r = '/' + m[1];
      if (!/[:*]/.test(r)) set.add(r);
    }
  }
  return [...set].sort();
}

async function settle(page) {
  await page.waitForFunction(() => {
    const c = window.Vaadin?.Flow?.clients;
    return !!c && Object.values(c).length > 0 && Object.values(c).every((x) => !x.isActive?.());
  }, undefined, { timeout: 20000 }).catch(() => undefined);
  await page.evaluate(() => document.fonts?.ready);
  await page.waitForFunction(() => {
    const len = (document.body.innerText || '').trim().length;
    const stable = window.__ssLen === len && len > 20;
    window.__ssLen = len;
    return stable;
  }, undefined, { timeout: 30000, polling: 400 }).catch(() => undefined);
  await page.waitForTimeout(300);
}

/** Loads a route (optionally with one stylesheet blocked) and returns 4 screenshots + requested css names. */
async function capture(ctx, route, blocked) {
  const page = await ctx.newPage();
  const requested = new Set();
  page.on('request', (r) => {
    const p = new URL(r.url()).pathname;
    if (p.endsWith('.css')) requested.add(path.posix.basename(p));
  });
  if (blocked) {
    await page.route((u) => u.pathname.endsWith('/' + blocked), (r) => r.fulfill({ status: 200, contentType: 'text/css', body: '' }));
  }
  try {
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto(BASE + route, { waitUntil: 'domcontentloaded', timeout: 60000 });
    await page.locator('body').waitFor({ state: 'visible', timeout: 30000 });
    await settle(page);
    const shot = () => page.screenshot({ animations: 'disabled', caret: 'hide' });
    const shots = {};
    shots['light-1280'] = await shot();
    await page.setViewportSize({ width: 390, height: 800 });
    await page.waitForTimeout(400);
    shots['light-390'] = await shot();
    await page.evaluate(() => {
      const h = document.documentElement;
      h.setAttribute('theme', 'dark');
      h.style.colorScheme = 'dark';
    });
    await page.waitForTimeout(400);
    shots['dark-390'] = await shot();
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.waitForTimeout(400);
    shots['dark-1280'] = await shot();
    return { shots, requested: [...requested] };
  } finally {
    await page.close();
  }
}

function diffRatio(a, b) {
  const A = PNG.sync.read(a);
  const B = PNG.sync.read(b);
  if (A.width !== B.width || A.height !== B.height) return 1;
  let n = 0;
  for (let i = 0; i < A.data.length; i += 4) {
    if (Math.abs(A.data[i] - B.data[i]) > PIXEL_THRESHOLD || Math.abs(A.data[i + 1] - B.data[i + 1]) > PIXEL_THRESHOLD || Math.abs(A.data[i + 2] - B.data[i + 2]) > PIXEL_THRESHOLD) n++;
  }
  return n / (A.width * A.height);
}

function worst(a, b) {
  let max = 0;
  let where = '';
  for (const k of Object.keys(a)) {
    const r = diffRatio(a[k], b[k]);
    if (r > max) {
      max = r;
      where = k;
    }
  }
  return { ratio: max, where };
}

async function pool(items, n, fn) {
  let i = 0;
  await Promise.all(Array.from({ length: n }, async () => {
    while (i < items.length) await fn(items[i++]);
  }));
}

const load = () => (fs.existsSync(OUT_JSON) ? JSON.parse(fs.readFileSync(OUT_JSON, 'utf8')) : { routes: {}, probes: {} });
const save = (d) => fs.writeFileSync(OUT_JSON, JSON.stringify(d, null, 1));

async function probe() {
  const inv = inventory();
  const data = load();
  const browser = await chromium.launch();
  const mk = () => browser.newContext({ viewport: { width: 1280, height: 800 }, colorScheme: 'light', reducedMotion: 'reduce' });
  const baseShots = {}; // route -> shots, kept in memory only

  const routes = (process.env.ROUTES ? process.env.ROUTES.split(',') : discoverRoutes());
  console.log(`crawling ${routes.length} routes`);
  await pool(routes, WORKERS, async (route) => {
    const ctx = await mk();
    try {
      const a = await capture(ctx, route, null);
      const b = await capture(ctx, route, null);
      baseShots[route] = a.shots;
      const noise = worst(a.shots, b.shots).ratio;
      data.routes[route] = { css: a.requested.filter((n) => inv[n]), noise };
      console.log(`  ${route}: ${data.routes[route].css.length} css, noise ${(noise * 100).toFixed(3)}%`);
    } catch (e) {
      data.routes[route] = { css: [], noise: 1, error: String(e).slice(0, 120) };
      console.log(`  ${route}: FAILED ${String(e).slice(0, 80)}`);
    } finally {
      await ctx.close();
    }
  });
  save(data);

  const usable = Object.entries(data.routes).filter(([, v]) => !v.error && v.noise < 0.01).map(([r]) => r);
  const names = Object.keys(inv).filter((n) => !FOUNDATION.has(n) && (!process.env.FILES || process.env.FILES.split(',').includes(n)));
  const jobs = [];
  for (const name of names) {
    const loaded = usable.filter((r) => data.routes[r].css.includes(name));
    if (!loaded.length) {
      data.probes[name] = { loadedOn: 0, tested: [] };
      continue;
    }
    const stem = name.replace(/\.css$/, '').replace(/-(lit-renderer|demo)$/, '');
    const pref = loaded.filter((r) => r.includes(stem));
    const spread = loaded.filter((r, i) => i % Math.max(1, Math.floor(loaded.length / SAMPLE)) === 0);
    const pick = [...new Set([...pref, ...spread])].slice(0, SAMPLE);
    data.probes[name] = { loadedOn: loaded.length, tested: data.probes[name]?.tested ?? [], pick };
    for (const r of pick) if (!data.probes[name].tested.some((t) => t.route === r)) jobs.push({ name, route: r });
  }
  save(data);
  console.log(`probing ${jobs.length} (file, route) pairs`);

  let done = 0;
  await pool(jobs, WORKERS, async ({ name, route }) => {
    const ctx = await mk();
    try {
      if (!baseShots[route]) baseShots[route] = (await capture(ctx, route, null)).shots;
      const r = await capture(ctx, route, name);
      const w = worst(baseShots[route], r.shots);
      const noise = data.routes[route].noise;
      data.probes[name].tested.push({ route, ratio: +w.ratio.toFixed(5), where: w.where, noise: +noise.toFixed(5), changed: w.ratio > Math.max(MIN_RATIO, noise * 2) });
    } catch (e) {
      data.probes[name].tested.push({ route, error: String(e).slice(0, 100), changed: null });
    } finally {
      await ctx.close();
    }
    if (++done % 10 === 0) {
      save(data);
      console.log(`  ${done}/${jobs.length}`);
    }
  });
  save(data);
  await browser.close();
  console.log('done');
}

/** Group A files blocked on EVERY route that loads them; the audit is rewritten after each file. */
async function verify() {
  const inv = inventory();
  const data = load();
  data.verify ??= {};
  const wanted = process.env.FILES ? process.env.FILES.split(',') : Object.keys(data.probes).filter((n) => {
    const p = data.probes[n];
    return p.loadedOn > 0 && p.tested.length && p.tested.every((t) => t.changed === false);
  });
  const usable = Object.entries(data.routes).filter(([, v]) => !v.error && v.noise < 0.01).map(([r]) => r);
  const order = wanted.filter((n) => !data.verify[n]).sort((a, b) => data.probes[a].loadedOn - data.probes[b].loadedOn);
  console.log(`verifying ${order.length} files: ${order.join(', ')}`);
  const browser = await chromium.launch();
  const mk = () => browser.newContext({ viewport: { width: 1280, height: 800 }, colorScheme: 'light', reducedMotion: 'reduce' });
  const base = new Map();
  for (const name of order) {
    const routes = usable.filter((r) => data.routes[r].css.includes(name));
    const results = [];
    await pool(routes, WORKERS, async (route) => {
      const ctx = await mk();
      try {
        if (!base.has(route)) base.set(route, (await capture(ctx, route, null)).shots);
        const w = worst(base.get(route), (await capture(ctx, route, name)).shots);
        const noise = data.routes[route].noise;
        results.push({ route, ratio: +w.ratio.toFixed(5), where: w.where, changed: w.ratio > Math.max(MIN_RATIO, noise * 2) });
      } catch (e) {
        results.push({ route, error: String(e).slice(0, 100), changed: null });
      } finally {
        await ctx.close();
      }
    });
    const changed = results.filter((r) => r.changed);
    data.verify[name] = { routes: results.length, errors: results.filter((r) => r.changed === null).length, changed };
    save(data);
    report();
    console.log(`${name}: ${changed.length ? `DIFFERS on ${changed.length}/${results.length} (worst ${changed.sort((a, b) => b.ratio - a.ratio)[0].route} ${(changed[0].ratio * 100).toFixed(2)}%)` : `no difference on ${results.length}/${results.length} routes`}`);
  }
  await browser.close();
}

function report() {
  const inv = inventory();
  const data = load();
  const refs = javaRefs(Object.keys(inv));
  const rows = { delete: [], notLoaded: [], keep: [], error: [], foundation: [] };
  for (const f of Object.values(inv)) {
    const p = data.probes[f.name];
    const base = { ...f, java: [...new Set(refs[f.name])].slice(0, 4).join(', ') || '-' };
    if (FOUNDATION.has(f.name)) rows.foundation.push(base);
    else if (!p) rows.error.push({ ...base, note: 'not probed' });
    else if (!p.loadedOn) rows.notLoaded.push(base);
    else {
      const t = p.tested.filter((x) => x.changed !== null);
      const bad = p.tested.length - t.length;
      const changed = t.filter((x) => x.changed);
      if (!t.length || bad === p.tested.length) rows.error.push({ ...base, note: 'probe errors' });
      else if (changed.length) rows.keep.push({ ...base, loadedOn: p.loadedOn, tested: t.length, changed });
      else rows.delete.push({ ...base, loadedOn: p.loadedOn, tested: t.length, bad });
    }
  }
  // Promote / demote group A files according to the exhaustive verification.
  rows.verified = [];
  rows.delete = rows.delete.filter((x) => {
    const v = data.verify?.[x.name];
    if (!v) return true;
    if (v.changed.length) {
      rows.keep.push({ ...x, tested: v.routes, changed: v.changed });
    } else rows.verified.push({ ...x, v });
    return false;
  });
  const kb = (a) => a.reduce((s, x) => s + x.kb, 0).toFixed(0);
  const L = [];
  L.push('# CSS prune candidates (nothing deleted)', '');
  L.push('Generated by `demo/e2e/aura-migration/prune-probe.mjs`. **No source file was changed or removed.** Each stylesheet was blocked at request time,');
  L.push('and four screenshots (light 1280, light 390, dark 390, dark 1280) of a sample of the routes that load it were compared with an unblocked baseline.');
  L.push(`A change counts when more than max(${MIN_RATIO * 100}%, 2 x the route's own run-to-run noise) of the viewport differs (per-channel threshold ${PIXEL_THRESHOLD}/255).`, '');
  L.push('**Limits:** this proves "no visible difference on the sampled routes and states", not "unused". Hover, focus, validation, overlays and rarely opened dialogs are not captured,');
  L.push('and files loaded on many routes are only sampled. Review the Java column and the sampled coverage before deleting.', '');
  L.push('## Summary', '', '| Group | Files | KB |', '|---|---|---|');
  L.push(`| A1. Verified: no difference on every route that loads it | ${rows.verified.length} | ${kb(rows.verified)} |`);
  L.push(`| A2. No difference on sampled routes, not yet verified on all | ${rows.delete.length} | ${kb(rows.delete)} |`);
  L.push(`| B. Never requested on any route (check dynamic loading) | ${rows.notLoaded.length} | ${kb(rows.notLoaded)} |`);
  L.push(`| C. Visible difference when blocked (keep, or trim rules) | ${rows.keep.length} | ${kb(rows.keep)} |`);
  L.push(`| D. Could not be probed | ${rows.error.length} | ${kb(rows.error)} |`);
  L.push(`| Foundation (tokens, never candidates) | ${rows.foundation.length} | ${kb(rows.foundation)} |`, '');
  const tbl = (title, note, list, cols, row) => {
    L.push(`## ${title}`, '', note, '');
    if (!list.length) return L.push('_none_', '');
    L.push(cols.join(' | ').replace(/^/, '| ').replace(/$/, ' |'), cols.map(() => '---').join(' | ').replace(/^/, '| ').replace(/$/, ' |'));
    for (const x of list.sort((a, b) => b.kb - a.kb)) L.push(`| ${row(x).join(' | ')} |`);
    L.push('');
  };
  tbl('A1. Verified delete candidates', 'Blocking each file changed nothing on **every** crawled route that loads it (4 screenshots each: light/dark, 1280/390). Delete one at a time, then run the full Playwright suite. Check the Java column for conditional use first.', rows.verified,
    ['File', 'Module', 'KB', 'Routes checked', 'Errors', 'Referenced from Java'], (x) => [`\`${x.path}\``, x.module, x.kb, x.v.routes, x.v.errors, x.java]);
  tbl('A2. Delete candidates, sampled only', 'No difference on the sampled routes; the exhaustive check has not run or is pending.', rows.delete,
    ['File', 'Module', 'KB', 'Loaded on', 'Tested', 'Referenced from Java'], (x) => [`\`${x.path}\``, x.module, x.kb, `${x.loadedOn} routes`, `${x.tested}${x.bad ? ` (+${x.bad} errors)` : ''}`, x.java]);
  tbl('B. Never requested', 'No crawled route requests these on first render. They may still load from a dialog, a role-gated view or a route that needs parameters.', rows.notLoaded,
    ['File', 'Module', 'KB', 'Referenced from Java'], (x) => [`\`${x.path}\``, x.module, x.kb, x.java]);
  tbl('C. Visible difference (keep or trim)', 'Worst case shown. File-level blocking is coarse; large files here usually hold many redundant rules, so trim rule by rule.', rows.keep,
    ['File', 'KB', 'Changed on', 'Worst diff', 'Where'], (x) => {
      const w = x.changed.sort((a, b) => b.ratio - a.ratio)[0];
      return [`\`${x.path}\``, x.kb, `${x.changed.length}/${x.tested} sampled`, `${(w.ratio * 100).toFixed(2)}%`, `${w.route} (${w.where})`];
    });
  if (rows.error.length) tbl('D. Not probed', 'Re-run `probe` with `FILES=` to retry.', rows.error, ['File', 'KB', 'Note'], (x) => [`\`${x.path}\``, x.kb, x.note]);
  fs.writeFileSync(OUT_MD, L.join('\n'));
  console.log(`wrote ${path.relative(ROOT, OUT_MD)}: delete=${rows.delete.length} notLoaded=${rows.notLoaded.length} keep=${rows.keep.length} error=${rows.error.length}`);
}

const cmd = process.argv[2];
if (cmd === 'probe') await probe();
else if (cmd === 'verify') await verify();
else if (cmd === 'report') report();
else console.log('usage: node prune-probe.mjs probe|report');
