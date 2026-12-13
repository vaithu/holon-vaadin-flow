import { chromium, devices } from 'playwright';
const browser = await chromium.launch();
const out = [];
const info = async (page, label) => {
  const n = await page.locator('.bottom-tab-bar__tab').count();
  const vis = n ? await page.locator('.bottom-tab-bar').first().isVisible() : false;
  const bar = await page.locator('.material-app-bar').first().isVisible().catch(() => false);
  out.push(`${label}: tabs=${n} tabBarVisible=${vis} appBarVisible=${bar}`);
};
// desktop
let page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
await page.goto('http://127.0.0.1:8090/div'); await page.waitForSelector('vaadin-app-layout'); await page.waitForTimeout(3000);
await info(page, 'desktop 1280');
// desktop -> phone width
await page.setViewportSize({ width: 390, height: 844 }); await page.waitForTimeout(2500);
await info(page, 'resized to 390');
await page.setViewportSize({ width: 1280, height: 800 }); await page.waitForTimeout(2500);
await info(page, 'resized back to 1280');
await page.close();
// real phone
for (const name of ['iPhone 13', 'Pixel 7']) {
  const ctx = await browser.newContext({ ...devices[name] });
  page = await ctx.newPage();
  await page.goto('http://127.0.0.1:8090/crm-customers'); await page.waitForSelector('vaadin-app-layout'); await page.waitForTimeout(4000);
  await info(page, name);
  if (name === 'iPhone 13') {
    await page.screenshot({ path: 'tabs-iphone.png' });
    await page.locator('.bottom-tab-bar__tab').nth(2).click(); await page.waitForTimeout(2500);
    out.push('after tapping Quotes: ' + new URL(page.url()).pathname);
  }
  await ctx.close();
}
console.log(out.join('\n'));
await browser.close();
