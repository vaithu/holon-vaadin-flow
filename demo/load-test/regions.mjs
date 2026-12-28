import { chromium } from 'playwright';
const [path, w] = process.argv.slice(2);
const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: +(w || 1280), height: 900 } });
await p.goto('http://127.0.0.1:8090' + path); await p.waitForSelector('vaadin-grid', { timeout: 60000 }); await p.waitForTimeout(5000);
const r = await p.evaluate(() => {
  const page = document.querySelector('.app-view > div') || document.querySelector('.app-view');
  const count = (el) => { let n = 0; const walk = (e) => { for (const c of e.children) { if (c.closest('vaadin-grid') && c.localName !== 'vaadin-grid' && !c.localName.startsWith('vaadin-grid-column')) continue; n++; walk(c); } }; walk(el); return n; };
  const kids = [...page.children].map(c => ({ cls: (c.className || c.localName).toString().slice(0, 60), n: 1 + count(c) }));
  return { total: kids.reduce((s, k) => s + k.n, 0), kids };
});
console.log(path, w, 'server-origin elements ≈', r.total); r.kids.forEach(k => console.log(String(k.n).padStart(4), k.cls));
await b.close();
