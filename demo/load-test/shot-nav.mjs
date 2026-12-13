// node shot-nav.mjs <out.png> [group-label-to-expand]
import { chromium } from 'playwright';
const [out, expand] = process.argv.slice(2);
const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 1280, height: 900 } });
await p.goto('http://127.0.0.1:8090/crm-customers'); await p.waitForSelector('vaadin-side-nav-item', { timeout: 60000 }); await p.waitForTimeout(2500);
if (expand) { await p.locator('vaadin-side-nav-item', { hasText: expand }).first().click({ position: { x: 40, y: 10 } }); await p.waitForTimeout(1200); }
await p.screenshot({ path: out });
console.log('items', await p.locator('vaadin-side-nav-item').count());
await b.close();
