import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';
import { newScoped, openRoute } from './helpers';
import { SCHEMES } from './routes';

/**
 * Colour-contrast audit (axe) plus a keyboard focus-visibility probe.
 *   ROUTES=/customers,/inputs npx playwright test e2e/aura-migration/a11y.spec.ts
 */
const routes = (process.env.ROUTES || '/customers,/inputs,/button,/dialog,/tabs,/invoices').split(',');

test.use({ trace: 'off', screenshot: 'off' });

for (const route of routes) {
  test(`a11y ${route}`, async ({ browser }) => {
    test.setTimeout(240_000);
    const report: string[] = [];
    for (const scheme of SCHEMES) {
      const { ctx, page } = await newScoped(browser, scheme, 1280, 800);
      try {
        await openRoute(page, route, scheme);
        const res = await new AxeBuilder({ page }).withRules(['color-contrast']).analyze();
        for (const v of res.violations) {
          for (const n of v.nodes.slice(0, 5)) {
            report.push(`[${scheme}] contrast ${n.target.join(' ')} :: ${(n.any[0]?.message ?? '').slice(0, 120)}`);
          }
        }
        await page.keyboard.press('Tab');
        await page.keyboard.press('Tab');
        const focus = await page.evaluate(() => {
          let el: Element | null = document.activeElement;
          while (el && el.shadowRoot && el.shadowRoot.activeElement) el = el.shadowRoot.activeElement;
          if (!el || el === document.body) return 'none';
          const cs = getComputedStyle(el);
          const host = (document.activeElement as HTMLElement) ?? el;
          const hs = getComputedStyle(host);
          const visible = (s: CSSStyleDeclaration) => (s.outlineStyle !== 'none' && parseFloat(s.outlineWidth) > 0) || s.boxShadow !== 'none';
          // fields draw the ring on the shadow [part~=input-field] of the owning web component
          const owner = (el.getRootNode() as ShadowRoot).host ?? (el.closest('[focused]') as HTMLElement | null) ?? el.parentElement?.closest('vaadin-text-field,vaadin-combo-box,vaadin-select,vaadin-number-field,vaadin-email-field,vaadin-password-field,vaadin-date-picker');
          const part = owner?.shadowRoot?.querySelector('[part~="input-field"]') as HTMLElement | null;
          const fieldOk = !!part && visible(getComputedStyle(part));
          return visible(cs) || visible(hs) || fieldOk || host.hasAttribute('focus-ring') || owner?.hasAttribute('focused') && fieldOk ? 'ok' : `no ring on <${host.localName}>`;
        });
        if (focus !== 'ok' && focus !== 'none') report.push(`[${scheme}] focus ${focus}`);
      } finally {
        await ctx.close();
      }
    }
    console.log(`A11Y ${route}: ${report.length} issue(s)\n${report.join('\n')}`);
    expect(report.filter((r) => r.includes('focus'))).toEqual([]);
  });
}
