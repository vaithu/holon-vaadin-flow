import { chromium } from 'playwright';
import { readFileSync, readdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join, resolve } from 'node:path';
import { Metrics, summarize, evaluate } from './metrics.mjs';
import { writeReport } from './report.mjs';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const arg = (n, d) => {
  const i = process.argv.indexOf('--' + n);
  return i > 0 ? process.argv[i + 1] : d;
};
const profileName = arg('profile', 'smoke');
const baseUrl = arg('base-url', 'http://localhost:8080').replace(/\/$/, '');
const out = resolve(arg('out', join(root, 'target', 'load-report')));
const profile = JSON.parse(readFileSync(join(root, 'profiles', profileName + '.json'), 'utf8'));
// quick overrides: --users 10 --duration 60
if (arg('users')) profile.users = +arg('users');
if (arg('duration')) profile.durationSec = +arg('duration');
const headed = process.argv.includes('--headed');

const available = {};
for (const f of readdirSync(join(root, 'src', 'scenarios'))) {
  const m = await import('./scenarios/' + f);
  available[m.name] = m;
}
const selected = profile.scenarios.map(n => {
  if (!available[n]) throw new Error('Unknown scenario ' + n);
  return available[n];
});

const sleep = ms => new Promise(r => setTimeout(r, ms));
const rnd = ([a, b]) => a + Math.random() * (b - a);
const metrics = new Metrics();
const browser = await chromium.launch({ headless: !headed });
const t0 = Date.now();
const endAt = t0 + (profile.rampUpSec + profile.durationSec) * 1000;
console.log('Load test ' + profileName + ' -> ' + baseUrl + ': ' + profile.users + ' users, ramp '
  + profile.rampUpSec + 's, hold ' + profile.durationSec + 's');

async function virtualUser(i) {
  await sleep((profile.rampUpSec * 1000 * i) / Math.max(1, profile.users));
  const ctx = await browser.newContext({ viewport: { width: 1280, height: 800 } });
  const page = await ctx.newPage();
  page.on('requestfinished', async req => {
    if (!req.url().includes('v-r=uidl')) return;
    const t = req.timing();
    if (t.responseEnd > 0) metrics.uidl.push(Math.round(t.responseEnd));
    try { metrics.uidlBytes += (await req.sizes()).responseBodySize; } catch { /* page closed */ }
  });
  let n = 0;
  while (Date.now() < endAt) {
    const sc = selected[n++ % selected.length];
    let broken = false;
    const step = async (stepName, fn) => {
      if (broken) return;
      const key = sc.name + '.' + stepName;
      const s = Date.now();
      try {
        await fn();
        metrics.addStep(key, Date.now() - s, true);
      } catch (e) {
        broken = true;
        metrics.addStep(key, Date.now() - s, false);
        metrics.errors.push('user ' + i + ' ' + key + ': ' + String(e).split('\n')[0]);
      }
    };
    await sc.run({ page, baseUrl, step });
    metrics.iterations++;
    await sleep(rnd(profile.thinkTimeMs || [500, 1500]));
  }
  await ctx.close();
}

await Promise.all(Array.from({ length: profile.users }, (_, i) => virtualUser(i)));
await browser.close();

const summary = summarize(metrics, Math.round((Date.now() - t0) / 1000));
const fails = evaluate(summary, profile.thresholds);
writeReport(out, profileName, profile, summary, fails);
console.table(Object.fromEntries(Object.entries(summary.steps).map(([k, s]) =>
  [k, { ok: s.count, failed: s.failed, p50: s.p50, p95: s.p95, max: s.max }])));
console.log('UIDL: ' + summary.uidl.count + ' req, p95 ' + summary.uidl.p95 + 'ms | report: ' + out);
if (summary.errors.length) console.error(summary.errors.slice(0, 5).join('\n'));
if (fails.length) {
  console.error('THRESHOLD FAILURES:\n - ' + fails.join('\n - '));
  process.exit(1);
}
