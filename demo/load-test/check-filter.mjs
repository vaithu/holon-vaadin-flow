import { chromium } from 'playwright';
const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 1280, height: 900 } });
const errs = []; p.on('pageerror', e => errs.push(String(e).slice(0, 150)));
await p.goto('http://127.0.0.1:8090/crm-customers'); await p.waitForSelector('vaadin-grid', { timeout: 60000 }); await p.waitForTimeout(3000);
const before = await p.locator('.filter-panel__row, .filter-panel').count();
await p.locator('vaadin-button.grid-toolbar__filter').click(); await p.waitForTimeout(2000);
const rows = await p.locator('.filter-panel__row').count();
console.log('panel nodes before open:', before, '| rows after open:', rows, '| add/clear/apply buttons:', await p.locator('.filter-panel__add, .filter-panel__clear, .filter-panel__apply').count());
// use the filter: first row -> pick a property, value, apply
await p.screenshot({ path: 'filter-open.png' });
// close and reopen: still exactly one row
await p.keyboard.press('Escape'); await p.waitForTimeout(800);
await p.locator('vaadin-button.grid-toolbar__filter').click(); await p.waitForTimeout(1500);
console.log('rows after reopen:', await p.locator('.filter-panel__row').count());
console.log('page errors:', JSON.stringify(errs));
await b.close();
