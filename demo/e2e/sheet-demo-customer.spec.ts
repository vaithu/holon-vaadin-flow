import { expect, test } from '@playwright/test';

for (const [name, viewport] of [['desktop', { width: 1280, height: 800 }], ['phone', { width: 390, height: 844 }]] as const) {
  test(`sheet demo: edit a customer and see the table update (${name})`, async ({ page }) => {
    await page.setViewportSize(viewport);
    await page.goto('/sheet');
    await page.getByRole('gridcell', { name: 'Daniel Okafor' }).first().click();
    const sheet = page.locator('.sheet--open');
    await expect(sheet).toHaveCount(1);
    const save = sheet.getByRole('button', { name: 'Save changes' });
    await expect(save).toBeVisible();

    const nameField = sheet.getByLabel('Name');
    await nameField.fill('');
    await save.click();
    await expect(sheet).toHaveCount(1);

    await nameField.fill('Daniel Okafor-Smith');
    await save.click();

    await expect(page.locator('.sheet--open')).toHaveCount(0);
    await expect(page.getByRole('gridcell', { name: 'Daniel Okafor-Smith' }).first()).toBeVisible();
  });
}
