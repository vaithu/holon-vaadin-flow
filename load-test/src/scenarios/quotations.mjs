import { dataRows, waitForVaadinIdle } from '../lib/vaadin.mjs';

export const name = 'quotations';

export async function run({ page, baseUrl, step }) {
  await step('open-list', async () => {
    await page.goto(baseUrl + '/quotations');
    await dataRows(page).nth(2).waitFor({ timeout: 90000 });
    await waitForVaadinIdle(page);
  });
  await step('scroll-list', async () => {
    // triggers the next lazy chunk of the data source
    await dataRows(page).last().scrollIntoViewIfNeeded();
    await waitForVaadinIdle(page);
  });
}
