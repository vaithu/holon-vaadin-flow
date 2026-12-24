import { expect, test } from '@playwright/test';

test('Appearance defaults to Acme on mobile without a saved brand', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.addInitScript(() => localStorage.removeItem('vaadin-aura-theme'));
  await page.goto('/new-customer-crm');

  await expect(page.locator('.ecf')).toBeVisible();
  await expect(page.locator('link[data-aura-preset="brand-aura-acme.css"]')).toHaveAttribute('media', 'all');
});

test('Appearance defaults to Lime on desktop without a saved brand', async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.addInitScript(() => localStorage.removeItem('vaadin-aura-theme'));
  await page.goto('/new-customer-crm');

  await expect(page.locator('.ecf')).toBeVisible();
  await expect(page.locator('link[data-aura-preset="brand-aura-lime.css"]')).toHaveAttribute('media', 'all');
});
