import { chromium } from 'playwright';
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
await page.goto('http://127.0.0.1:8090/div');
await page.waitForSelector('vaadin-app-layout', { timeout: 60000 });
await page.waitForTimeout(3000);
const buttons = page.locator('vaadin-button[theme~="icon"], vaadin-avatar');
const n = await buttons.count();
const results = [];
for (const [i, expected] of [[0, 'New release'], [1, 'Deutsch'], [-1, 'Sign out']]) {
  const target = i >= 0 ? page.locator('vaadin-button[theme~="icon"]').nth(i) : page.locator('vaadin-avatar').first();
  await target.click();
  await page.waitForTimeout(800);
  const ok = await page.locator('vaadin-context-menu-item', { hasText: expected }).first().isVisible().catch(() => false);
  results.push(`${expected}: ${ok}`);
  await page.keyboard.press('Escape'); await page.waitForTimeout(400);
}
// second open of the first menu: items must not be duplicated
await page.locator('vaadin-button[theme~="icon"]').nth(0).click(); await page.waitForTimeout(800);
results.push('bell items after 2nd open: ' + await page.locator('vaadin-context-menu-item').count());
await page.screenshot({ path: 'menu-check.png' });
console.log(results.join('\n'));
await browser.close();
