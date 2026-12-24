// Records the UIDL RPCs of one real browser session per scenario (list load, then search and clear the search) into
// src/test/resources/loadtest/k6/rpc/<scenario>.json. Run from demo/ against a seeded stack:
//   BASE=http://localhost:18080 node load-test/record-scenarios.mjs
import { chromium } from 'playwright';
import { mkdirSync, writeFileSync } from 'node:fs';

const BASE = process.env.BASE || 'http://localhost:18080';
const OUT = 'src/test/resources/loadtest/k6/rpc';
const SCENARIOS = {
  customers: { route: 'crm-customers', rowText: /Load Customer \d+/ },
  quotations: { route: 'quotations', rowText: /Q-LT-\d+/ },
  invoices: { route: 'invoices', rowText: /INV-LT-\d+/ },
};

mkdirSync(OUT, { recursive: true });
const browser = await chromium.launch();
for (const [name, s] of Object.entries(SCENARIOS)) {
  const page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
  const init = [];
  const uidl = [];
  let phase = 'list';
  page.on('request', r => {
    const u = r.url();
    if (r.method() === 'GET' && u.includes('v-r=init')) init.push(u.replace(/^https?:\/\/[^/]+/, ''));
    if (r.method() === 'POST' && u.includes('v-r=uidl')) {
      const b = JSON.parse(r.postData());
      if (b.rpc && b.rpc.length) uidl.push({ phase, rpc: b.rpc });
    }
  });
  await page.goto(`${BASE}/${s.route}`);
  await page.getByText(s.rowText).first().waitFor({ timeout: 30000 });
  await page.waitForTimeout(5000);
  phase = 'search';
  const box = page.locator('.grid-toolbar__search input').first();
  await box.fill('a');
  await box.press('Enter');
  await page.waitForTimeout(3000);
  phase = 'clear';
  await box.fill('');
  await box.press('Enter');
  await page.waitForTimeout(3000);
  const of = ph => uidl.filter(x => x.phase === ph).map(x => x.rpc);
  console.log(name, 'init', init.length, 'list', of('list').length, 'search', of('search').length, 'clear', of('clear').length);
  writeFileSync(`${OUT}/${name}.json`, JSON.stringify({ route: s.route, init: init[0], list: of('list'), search: of('search'), clear: of('clear') }));
  await page.close();
}
await browser.close();
