// node tally.mjs <path> [width]  — element tally of the view area (light DOM only, outside the app layout's drawer/navbar)
import { chromium } from 'playwright';
const [path, w] = process.argv.slice(2);
const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: +(w || 1280), height: 900 } });
await p.goto('http://127.0.0.1:8090' + path); await p.waitForSelector('vaadin-app-layout', { timeout: 60000 }); await p.waitForTimeout(5000);
const r = await p.evaluate(() => {
  const root = document.querySelector('vaadin-app-layout > :not([slot])') || document.querySelector('.app-view');
  const host = document.querySelector('.app-view') || root;
  const tally = {}; let total = 0;
  const walk = (el) => { for (const c of el.children) { total++; const t = c.localName; tally[t] = (tally[t] || 0) + 1; walk(c); } };
  walk(host);
  const top = Object.entries(tally).sort((a, b) => b[1] - a[1]).slice(0, 18);
  return { total, top };
});
console.log(path, 'view elements:', r.total); r.top.forEach(([t, n]) => console.log(String(n).padStart(5), t));
await b.close();
