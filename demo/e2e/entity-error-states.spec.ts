import { expect, test } from '@playwright/test';

/**
 * What an entity list says when its data fails to load, and when the user may not see it.
 *
 * - /failing-entities: the data source throws, so the list shows "Couldn't load contacts", the app's detail line and a
 *   "Try again" button.
 * - /denied-entities: the user lacks the screen permission, so the list shows "You don't have access" and the scope.
 *
 * Screenshots go to target/entity-error-shots (iOS and Android widths 320 and 390, plus desktop).
 */

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36';
const OUT = 'target/entity-error-shots';
const LOAD = 120_000;

test.describe.configure({ timeout: 240_000 });

const targets = [
  { name: 'desktop', use: { viewport: { width: 1440, height: 900 } } },
  { name: 'ios-390', use: { viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, userAgent: IOS_UA } },
  { name: 'ios-320', use: { viewport: { width: 320, height: 568 }, isMobile: true, hasTouch: true, userAgent: IOS_UA } },
  { name: 'android-390', use: { viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, userAgent: ANDROID_UA } },
  { name: 'android-320', use: { viewport: { width: 320, height: 568 }, isMobile: true, hasTouch: true, userAgent: ANDROID_UA } },
];

for (const target of targets) {
  test.describe(target.name, () => {
    test.use(target.use);

    test('a failed load shows the error state and offers to try again', async ({ page }) => {
      await page.goto('/failing-entities', { waitUntil: 'domcontentloaded' });
      await expect(page.getByText("Couldn't load contacts")).toBeVisible({ timeout: LOAD });
      await expect(page.getByText('GET /v1/contacts → 503')).toBeVisible();
      const retry = page.getByRole('button', { name: 'Try again' });
      await expect(retry).toBeVisible();
      await page.screenshot({ path: `${OUT}/${target.name}-error.png` });
      // the source still fails, so trying again lands on the same state
      await retry.click();
      await expect(page.getByText("Couldn't load contacts")).toBeVisible({ timeout: 30_000 });
    });

    test('a user without the permission gets the no-access state and no data', async ({ page }) => {
      await page.goto('/denied-entities', { waitUntil: 'domcontentloaded' });
      await expect(page.getByText("You don't have access")).toBeVisible({ timeout: LOAD });
      await expect(page.getByText('scope=all_contacts · missing')).toBeVisible();
      await expect(page.getByRole('button', { name: 'Try again' })).toHaveCount(0);
      await expect(page.locator('vaadin-grid')).toHaveCount(0);
      await page.screenshot({ path: `${OUT}/${target.name}-denied.png` });
    });
  });
}
