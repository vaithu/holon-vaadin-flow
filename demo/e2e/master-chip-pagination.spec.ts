import { expect, test } from '@playwright/test';

test.use({ viewport: { width: 1440, height: 1000 } });

test('All restores the full page after a chip narrows the master results', async ({ page }) => {
  await page.goto('/crm-customers/9999', { waitUntil: 'domcontentloaded' });
  const grid = page.getByRole('treegrid');
  await expect(grid).toBeVisible({ timeout: 30_000 });
  await page.getByRole('button', { name: 'Grid options', exact: true }).click();
  await page.getByText('Toggle view mode', { exact: true }).click();

  const search = page.getByRole('textbox', { name: 'Search', exact: true });
  await search.fill('Systems 0999');
  await search.press('Enter');
  await expect(grid).toHaveAttribute('aria-rowcount', '10');

  await page.getByRole('button', { name: 'Active', exact: true }).click();
  await expect(grid).toHaveAttribute('aria-rowcount', '5');
  await expect(page.getByText('Nimbus Systems 09997', { exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'All', exact: true }).click();
  await expect(grid).toHaveAttribute('aria-rowcount', '10');
  await expect(page.getByText('Pioneer Systems 09999', { exact: true })).toBeVisible();
  await expect(page.getByText('Granite Systems 09990', { exact: true }).first()).toBeVisible();
});
