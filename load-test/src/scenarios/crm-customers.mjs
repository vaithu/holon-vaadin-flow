import { dataRows, waitForVaadinIdle } from '../lib/vaadin.mjs';

export const name = 'crm-customers';

export async function run({ page, baseUrl, step }) {
  await step('open-list', async () => {
    await page.goto(baseUrl + '/crm-customers');
    await dataRows(page).nth(2).waitFor({ timeout: 90000 });
    await waitForVaadinIdle(page);
  });
  await step('open-detail', async () => {
    await page.locator('vaadin-grid-cell-content').filter({ hasText: /C-(?:2026|SEED)-\d+/ }).first().click();
    await page.waitForURL(/crm-customer-detail|id=/, { timeout: 90000 });
    await waitForVaadinIdle(page);
  });
  await step('back-to-list', async () => {
    await page.goBack();
    await dataRows(page).nth(2).waitFor({ timeout: 90000 });
    await waitForVaadinIdle(page);
  });
}
