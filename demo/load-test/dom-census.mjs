// Counts the light-DOM elements Flow keeps a server-side StateNode for, per screen, grouped by tag and by region.
// Run from demo/ against a seeded stack: BASE=http://localhost:18080 node load-test/dom-census.mjs
import { chromium } from 'playwright';

const BASE = process.env.BASE || 'http://localhost:18080';
const SCREENS = { customers: 'crm-customers', quotations: 'quotations', invoices: 'invoices' };

const census = () => {
  const tags = {};
  const regions = {};
  let total = 0;
  const visit = (el, region) => {
    total++;
    const tag = el.tagName.toLowerCase();
    tags[tag] = (tags[tag] || 0) + 1;
    const cls = (el.getAttribute('class') || '').split(/\s+/)[0];
    const next = cls && /^(crm|iyen|entity|list|detail|app|nav|kpi|filter|toolbar|header|footer|sheet|tab)/.test(cls) ? `${tag}.${cls}` : region;
    regions[next] = (regions[next] || 0) + 1;
    for (const c of el.children) visit(c, next);
  };
  visit(document.body, 'body');
  return { total, tags, regions, gridRows: document.querySelectorAll('vaadin-grid-cell-content').length };
};

const top = (o, n) => Object.entries(o).sort((a, b) => b[1] - a[1]).slice(0, n).map(([k, v]) => `${v}\t${k}`).join('\n');

const browser = await chromium.launch();
for (const [name, route] of Object.entries(SCREENS)) {
  const page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
  await page.goto(`${BASE}/${route}`);
  await page.waitForTimeout(6000);
  const r = await page.evaluate(census);
  console.log(`\n=== ${name}: ${r.total} light-DOM elements, ${r.gridRows} grid cell contents`);
  console.log('-- by tag\n' + top(r.tags, 12));
  console.log('-- by region\n' + top(r.regions, 10));
  await page.close();
}
await browser.close();
