import { expect, test } from '@playwright/test';

test.use({ viewport: { width: 1400, height: 900 } });

test('editing a quotation pre-fills it and saving opens its detail', async ({ page }) => {
  await page.goto('/quotations/1/edit', { waitUntil: 'domcontentloaded' });
  await expect(page.getByText(/Edit quotation/i).first()).toBeVisible({ timeout: 30_000 });
  await expect(page.getByRole('textbox', { name: 'Customer' })).not.toHaveValue('', { timeout: 15_000 });
  const owner = page.getByRole('textbox', { name: 'Owner' });
  await owner.fill('Maria Schmidt');
  await page.getByRole('button', { name: 'Save quotation' }).first().click();
  await expect(page).toHaveURL(/\/quotations\/1$/, { timeout: 20_000 });
  await expect(page.getByRole('tab', { name: 'Line items' })).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('vaadin-grid').first()).toBeVisible();
});

test('the detail shows the saved row highlighted in the master', async ({ page }) => {
  await page.goto('/quotations/1', { waitUntil: 'domcontentloaded' });
  await expect(page.locator('vaadin-grid').first()).toBeVisible({ timeout: 30_000 });
  await expect.poll(() => page.evaluate(() =>
    [...document.querySelectorAll('vaadin-grid-cell-content')]
      .some(c => (c.assignedSlot?.parentElement?.getAttribute('part') ?? '').includes('mdl-selected'))),
    { timeout: 15_000 }).toBe(true);
});
