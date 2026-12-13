// Records the UIDL RPCs of one real browser session (list load, then open a row) into consts.cjs.
import { chromium } from 'playwright';
import { writeFileSync } from 'node:fs';

const BASE = process.env.BASE || 'http://localhost:8090';
const browser = await chromium.launch();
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
await page.goto(BASE + '/crm-customers');
await page.waitForSelector('vaadin-grid, [class*=list]', { timeout: 30000 });
await page.waitForTimeout(4000);
phase = 'open';
const row = page.locator('.crm-cell__name').nth(3);
await row.click();
await page.waitForTimeout(4000);
await browser.close();

const LIST = uidl.filter(x => x.phase === 'list').map(x => x.rpc);
const OPEN = uidl.filter(x => x.phase === 'open').map(x => x.rpc);
console.log('init', init.length, 'list', LIST.length, 'open', OPEN.length);
writeFileSync('consts.cjs', 'module.exports = ' + JSON.stringify({ INIT: init[0], LIST, OPEN }) + ';\n');
