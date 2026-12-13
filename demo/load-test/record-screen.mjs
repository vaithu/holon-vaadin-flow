// Records the init URL and UIDL RPCs of one real browser load of a screen: node record-screen.mjs <name> <path>
import { chromium } from 'playwright';
import { writeFileSync } from 'node:fs';
const [name, path] = process.argv.slice(2);
const BASE = process.env.BASE || 'http://localhost:8090';
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
const init = [], LIST = [];
page.on('request', r => {
  const u = r.url();
  if (r.method() === 'GET' && u.includes('v-r=init')) init.push(u.replace(/^https?:\/\/[^/]+/, ''));
  if (r.method() === 'POST' && u.includes('v-r=uidl')) {
    const b = JSON.parse(r.postData());
    if (b.rpc && b.rpc.length) LIST.push(b.rpc);
  }
});
await page.goto(BASE + path);
await page.waitForTimeout(8000);
await browser.close();
console.log(name, 'init', init.length, 'rpc batches', LIST.length);
writeFileSync(`consts-${name}.cjs`, 'module.exports = ' + JSON.stringify({ INIT: init[0], LIST, OPEN: [] }) + ';\n');
