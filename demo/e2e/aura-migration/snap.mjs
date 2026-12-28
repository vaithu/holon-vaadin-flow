import { chromium } from '@playwright/test';

const [route = '/crm-customers', out = 'shot.png', scheme = 'light', width = '1440'] = process.argv.slice(2);
const b = await chromium.launch();
const ctx = await b.newContext({ viewport: { width: +width, height: 900 }, colorScheme: scheme });
const p = await ctx.newPage();
await p.goto('http://localhost:8080' + route, { waitUntil: 'domcontentloaded' });
await p.waitForTimeout(25000);
await p.screenshot({ path: out });
await b.close();
