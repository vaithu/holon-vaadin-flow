import { expect, test } from '@playwright/test';
import { formatProblems, newScoped, openRoute, shoot, shotPath } from './helpers';
import { OVERLAY_ROUTES, routeSlug, SCHEMES, WIDTHS } from './routes';

/**
 * Overlay / dialog / notification states: on each overlay demo route, click every button in
 * the view content in turn, capture the resulting state, then dismiss it.
 *
 *   PHASE=baseline npx playwright test e2e/aura-migration/states.spec.ts
 */
const MAX_BUTTONS = 12;
const BUTTONS = 'main vaadin-button:visible, main button:visible';

test.use({ trace: 'off', screenshot: 'off' });

for (const route of OVERLAY_ROUTES) {
  test(`states ${route}`, async ({ browser }) => {
    test.setTimeout(300_000);
    const failures: string[] = [];
    for (const scheme of SCHEMES) {
      for (const w of WIDTHS) {
        const { ctx, page, problems } = await newScoped(browser, scheme, w.width, w.height);
        try {
          await openRoute(page, route, scheme);
          const count = Math.min(await page.locator(BUTTONS).count(), MAX_BUTTONS);
          for (let i = 0; i < count; i++) {
            const btn = page.locator(BUTTONS).nth(i);
            const label = ((await btn.innerText().catch(() => '')) || `btn${i}`).trim().replace(/[^\w]+/g, '_').slice(0, 30) || `btn${i}`;
            await btn.click({ timeout: 5_000, force: true }).catch(() => undefined);
            await page.waitForTimeout(600);
            await shoot(page, shotPath(scheme, w.name, `${routeSlug(route)}__${String(i).padStart(2, '0')}_${label}`));
            await page.keyboard.press('Escape');
            await page.waitForTimeout(250);
          }
          const p = formatProblems(problems);
          if (p) failures.push(`[${scheme} ${w.name}]\n${p}`);
        } finally {
          await ctx.close();
        }
      }
    }
    expect(failures, failures.join('\n---\n')).toEqual([]);
  });
}
