import { chromium } from 'playwright';
const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 1280, height: 900 } });
await p.goto('http://127.0.0.1:8090/crm-customers'); await p.waitForSelector('vaadin-grid', { timeout: 60000 }); await p.waitForTimeout(5000);
const r = await p.evaluate(() => {
  const out = {};
  for (const sel of ['.entity-list__card', '.fluid.gap-m']) {
    const el = document.querySelector(sel); const t = {};
    const walk = (e) => { for (const c of e.children) { if (c.closest('vaadin-grid') && !['vaadin-grid','vaadin-grid-column','vaadin-grid-sorter'].includes(c.localName) && !c.closest('vaadin-grid-column')) continue; t[c.localName + (c.className && typeof c.className==='string' ? '.' + c.className.split(' ')[0] : '')] = (t[c.localName + (c.className && typeof c.className==='string' ? '.' + c.className.split(' ')[0] : '')] || 0) + 1; walk(c); } };
    walk(el); out[sel] = Object.entries(t).sort((a, b) => b[1] - a[1]).slice(0, 22);
  }
  return out;
});
for (const [k, v] of Object.entries(r)) { console.log('==', k); v.forEach(([t, n]) => console.log(String(n).padStart(4), t)); }
await b.close();
