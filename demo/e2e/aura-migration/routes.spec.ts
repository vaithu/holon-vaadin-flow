import { expect, test } from '@playwright/test';
import { formatProblems, newScoped, openRoute, shoot, shotPath } from './helpers';
import { discoverRoutes, routeSlug, SCHEMES, WIDTHS } from './routes';

/**
 * Visits every @Route in light/dark at 375/768/1280, asserts no console errors or failed
 * requests, and stores a screenshot per combination under e2e/screenshots/<PHASE>/.
 *
 *   PHASE=baseline npx playwright test e2e/aura-migration/routes.spec.ts
 *   ROUTES=/dialog,/tabs npx playwright test ...    (subset)
 */
const only = (process.env.ROUTES || '').split(',').map((s) => s.trim()).filter(Boolean);
const routes = discoverRoutes().filter((r) => only.length === 0 || only.includes(r));

// contexts are created manually per scheme/width; Playwright's trace recorder conflicts with that
test.use({ trace: 'off', screenshot: 'off' });

for (const route of routes) {
  test(`route ${route}`, async ({ browser }) => {
    test.setTimeout(240_000);
    const failures: string[] = [];
    for (const scheme of SCHEMES) {
      for (const w of WIDTHS) {
        const { ctx, page, problems } = await newScoped(browser, scheme, w.width, w.height);
        try {
          await openRoute(page, route, scheme);
          const bodyText = await page.locator('body').innerText();
          if (/There was an exception while trying to navigate|Could not navigate to/.test(bodyText)) {
            failures.push(`[${scheme} ${w.name}] navigation error: ${bodyText.slice(0, 200)}`);
          }
          await shoot(page, shotPath(scheme, w.name, routeSlug(route)));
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
