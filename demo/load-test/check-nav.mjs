import { chromium, devices } from 'playwright';
const out = [];
const b = await chromium.launch();
let p = await b.newPage({ viewport: { width: 1280, height: 900 } });
const errors = []; p.on('pageerror', e => errors.push(String(e).slice(0, 160)));
await p.goto('http://127.0.0.1:8090/crm-customers'); await p.waitForSelector('app-side-nav vaadin-side-nav-item', { timeout: 60000 }); await p.waitForTimeout(2000);
const counts = await p.evaluate(() => ({ items: document.querySelectorAll('app-side-nav vaadin-side-nav-item').length,
  groups: document.querySelectorAll('app-side-nav vaadin-side-nav > vaadin-side-nav-item').length,
  icons: document.querySelectorAll('app-side-nav vaadin-side-nav-item > vaadin-icon[slot=prefix]').length,
  current: [...document.querySelectorAll('app-side-nav vaadin-side-nav-item[current]')].map(e => e.textContent.trim().slice(0, 30)),
  expanded: [...document.querySelectorAll('app-side-nav vaadin-side-nav-item[expanded]')].map(e => e.firstChild.textContent) }));
out.push('structure ' + JSON.stringify(counts));
// click a leaf in an expanded group; the page must not reload
await p.evaluate(() => { window.__marker = 'same-page'; });
await p.locator('app-side-nav vaadin-side-nav-item[slot=children]', { hasText: 'CRM Quotations' }).first().click();
await p.waitForTimeout(2500);
out.push('after click: path=' + new URL(p.url()).pathname + ' marker=' + await p.evaluate(() => window.__marker));
out.push('current now: ' + JSON.stringify(await p.evaluate(() => [...document.querySelectorAll('app-side-nav vaadin-side-nav-item[current]')].map(e => e.firstChild.textContent))));
// filter
await p.locator('app-side-nav .sidenav-search input').fill('dialog'); await p.waitForTimeout(800);
out.push('filter dialog -> visible: ' + JSON.stringify(await p.evaluate(() => [...document.querySelectorAll('app-side-nav vaadin-side-nav-item:not([hidden])')].map(e => e.firstChild.textContent.trim()))));
await p.locator('app-side-nav .sidenav-search input').fill(''); await p.waitForTimeout(600);
out.push('filter cleared -> hidden count: ' + await p.locator('app-side-nav vaadin-side-nav-item[hidden]').count());
// collapse
await p.locator('app-side-nav .sidenav-collapse-toggle').click(); await p.waitForTimeout(600);
const w1 = await p.evaluate(() => Math.round(document.querySelector('app-side-nav').getBoundingClientRect().width));
await p.screenshot({ path: 'nav-collapsed.png' });
await p.locator('app-side-nav .sidenav-collapse-toggle').click(); await p.waitForTimeout(600);
const w2 = await p.evaluate(() => Math.round(document.querySelector('app-side-nav').getBoundingClientRect().width));
out.push(`collapse width ${w1}px, expanded width ${w2}px`);
out.push('page errors: ' + JSON.stringify(errors));
await p.close();
// phone: drawer
const ctx = await b.newContext({ ...devices['iPhone 13'] }); p = await ctx.newPage();
await p.goto('http://127.0.0.1:8090/crm-customers'); await p.waitForSelector('app-side-nav', { state: 'attached', timeout: 60000 }); await p.waitForTimeout(2500);
out.push('phone: nav items in DOM = ' + await p.locator('app-side-nav vaadin-side-nav-item').count());
await b.close();
console.log(out.join('\n'));
