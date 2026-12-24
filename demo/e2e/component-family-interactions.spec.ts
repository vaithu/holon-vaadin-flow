import { expect, test } from '@playwright/test';

const platforms = [
  { name: 'ios', userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Version/17.4 Mobile/15E148 Safari/604.1' },
  { name: 'android', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36' },
];

for (const platform of platforms) {
  for (const width of [320, 375, 390]) {
    test.describe(`shared interactions ${platform.name} ${width}`, () => {
      test.use({ viewport: { width, height: 844 }, isMobile: true, hasTouch: true,
        userAgent: platform.userAgent });

      test('FAB actions are absent until opened and support dismissal and focus return', async ({ page }) => {
        await page.goto('/fab');
        const trigger = page.getByRole('button', { name: 'Actions', exact: true });
        const actions = page.getByRole('group', { name: 'Actions', exact: true });
        await expect(actions).toHaveCount(0);
        await expect(page.getByRole('button', { name: 'Compose', exact: true })).toHaveCount(1);
        await expect(trigger).toHaveAttribute('aria-expanded', 'false');
        await trigger.focus();
        await trigger.press('Enter');
        await expect(trigger).toHaveAttribute('aria-expanded', 'true');
        const compose = actions.getByRole('button', { name: 'Compose', exact: true });
        await expect(actions.getByRole('button', { name: 'Unavailable', exact: true })).toBeDisabled();
        await expect(compose).toBeFocused();
        expect((await compose.boundingBox())!.height).toBeGreaterThanOrEqual(44);
        expect((await compose.boundingBox())!.width).toBeGreaterThanOrEqual(100);
        await expect.poll(() => compose.evaluate(button => {
          const canvas = document.createElement('canvas');
          const context = canvas.getContext('2d')!;
          context.fillStyle = getComputedStyle(button).backgroundColor;
          context.fillRect(0, 0, 1, 1);
          return context.getImageData(0, 0, 1, 1).data[3];
        })).toBe(255);
        await expect(actions).toBeInViewport({ ratio: 1 });
        await expect(actions).toHaveScreenshot(`fab-actions-${platform.name}-${width}.png`,
          { animations: 'disabled', maxDiffPixelRatio: 0.01 });
        await compose.press('Escape');
        await expect(actions).toHaveCount(0);
        await expect(trigger).toBeFocused();
        await trigger.press('Space');
        await actions.getByRole('button', { name: 'Attach', exact: true }).click();
        await expect(page.getByText('Attach selected', { exact: true })).toBeVisible();
        await expect(actions).toHaveCount(0);
        await expect(trigger).toHaveAttribute('aria-expanded', 'false');
        await expect(trigger).toBeFocused();
        for (const position of ['bottom-start', 'bottom-end', 'bottom-center', 'top-start', 'top-end']) {
          await trigger.evaluate((button, position) => {
            button.parentElement!.classList.add(`fab-menu--pos-${position}`);
          }, position);
          await trigger.click();
          await expect(actions).toBeInViewport({ ratio: 1 });
          if (position.startsWith('bottom')) {
            const navTop = (await page.locator('.bottom-tab-bar').boundingBox())!.y;
            const box = (await trigger.boundingBox())!;
            expect(box.y + box.height).toBeLessThanOrEqual(navTop);
          }
          await actions.getByRole('button', { name: 'Compose', exact: true }).press('Escape');
          await expect(actions).toHaveCount(0);
          await trigger.evaluate((button, position) => {
            button.parentElement!.classList.remove(`fab-menu--pos-${position}`);
          }, position);
        }
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
      });

      test('save feedback distinguishes errors and warnings and has a touch-sized close control', async ({ page }) => {
        await page.goto('/notification');
        await page.getByRole('button', { name: 'Preview save error', exact: true }).click();
        const error = page.getByText('Customer could not be saved. Check the account details and try again.', { exact: true });
        await expect(error).toBeVisible();
        const close = page.getByRole('button', { name: 'Close', exact: true });
        const closeBounds = (await close.boundingBox())!;
        // Allow floating-point noise in Chromium's CSS-pixel geometry.
        expect(closeBounds.height).toBeGreaterThanOrEqual(44 - 0.001);
        expect(closeBounds.width).toBeGreaterThanOrEqual(44 - 0.001);
        await expect(page.locator('vaadin-notification-card[theme~="n-error"] vaadin-icon[src$="/lucide/circle-alert.svg"]')).toHaveCount(1);
        await expect(page.locator('vaadin-notification').last()).toHaveJSProperty('duration', 0);
        await expect(page.locator('vaadin-notification-card')).toHaveScreenshot(`save-error-${platform.name}-${width}.png`,
          { animations: 'disabled', maxDiffPixelRatio: 0.01 });
        await close.focus();
        await close.press('Enter');
        await expect(error).toHaveCount(0);
        await page.getByRole('button', { name: 'Preview save warning', exact: true }).click();
        await expect(page.getByText('Review the customer details before saving.', { exact: true })).toBeVisible();
        await expect(page.locator('vaadin-notification-card[theme~="n-warning"] vaadin-icon[src$="/lucide/triangle-alert.svg"]')).toHaveCount(1);
        await close.click();
        await page.getByRole('button', { name: 'Preview saved notification', exact: true }).click();
        await expect(page.getByText('Customer saved', { exact: true })).toBeVisible();
        await expect(page.locator('vaadin-notification-card[theme~="n-success"] vaadin-icon[src$="/lucide/check-circle.svg"]')).toHaveCount(1);
      });

      test('avatar uploads reject invalid files, recover and reset without hidden feedback', async ({ page }) => {
        await page.goto('/new-customer-crm');
        const picker = page.getByRole('group', { name: 'Image upload', exact: true });
        await expect(picker.getByRole('alert')).toHaveCount(0);
        await expect(picker.getByRole('status')).toHaveCount(0);
        const choose = async (name: string, mimeType: string, buffer: Buffer) => {
          const chooser = page.waitForEvent('filechooser');
          await picker.getByRole('button', { name: 'Upload logo', exact: true }).click();
          await (await chooser).setFiles({ name, mimeType, buffer });
        };
        await choose('notes.txt', 'text/plain', Buffer.from('not an image'));
        await expect(picker.getByRole('alert')).toBeVisible();
        await choose('large.png', 'image/png', Buffer.alloc(5 * 1024 * 1024 + 1));
        await expect(picker.getByRole('alert')).toContainText(/too big/i);
        await expect(picker).toHaveScreenshot(`upload-error-${platform.name}-${width}.png`,
          { animations: 'disabled', maxDiffPixelRatio: 0.01 });
        await choose('logo.png', 'image/png',
          Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a2ioAAAAASUVORK5CYII=', 'base64'));
        await expect(picker.getByRole('status')).toHaveText('Image uploaded');
        await expect(picker.getByRole('alert')).toHaveCount(0);
        await picker.getByRole('button', { name: 'Initials', exact: true }).click();
        await expect(picker.getByRole('status')).toHaveCount(0);
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
      });

      test('key-value commands and chips support keyboard, selected and disabled states', async ({ page }) => {
        await page.goto('/key-value-list');
        const action = page.getByRole('button', { name: 'Account history View activity' });
        await expect(action).toHaveAttribute('tabindex', '0');
        await action.focus();
        await expect(action).toBeFocused();
        await expect(action).toHaveCSS('outline-style', 'solid');
        await expect(action).toHaveScreenshot(`key-value-focus-${platform.name}-${width}.png`,
          { animations: 'disabled' });
        await action.press('Enter');
        await expect(page.getByText('Account history opened', { exact: true })).toBeVisible();
        const copy = page.locator('.kv-copy-btn').first();
        await expect(copy).toHaveCSS('opacity', '1');
        expect((await copy.boundingBox())!.width).toBeGreaterThanOrEqual(44);
        expect((await copy.boundingBox())!.height).toBeGreaterThanOrEqual(44);
        const edit = page.locator('.kv-edit-btn').first();
        await expect(edit).toHaveCSS('opacity', '1');
        await page.reload();
        await action.focus();
        await action.press('Space');
        await expect(page.getByText('Account history opened', { exact: true })).toBeVisible();
        await page.goto('/chip');
        const group = page.locator('.chip-group').first();
        const open = group.getByRole('button', { name: 'Open 14', exact: true });
        await open.focus();
        await expect(open).toHaveCSS('outline-style', 'solid');
        await open.press('Space');
        await expect(open).toHaveAttribute('aria-pressed', 'true');
        await expect(group.getByRole('button', { name: 'All 2418', exact: true }))
          .toHaveAttribute('aria-pressed', 'false');
        await expect(page.getByText('Active filter: Open', { exact: true })).toBeVisible();
        const disabled = page.locator('.chip-btn:disabled').first();
        await expect(disabled).toBeDisabled();
        await expect(disabled).toHaveAttribute('aria-pressed', 'false');
      });

      test('confirmation dialogs mount only declared controls and keep actions accessible', async ({ page }) => {
        await page.goto('/alert-dialog');
        const trigger = page.getByRole('button', { name: 'Open basic dialog', exact: true });
        await trigger.click();
        const dialog = page.getByRole('alertdialog', { name: 'Are you absolutely sure?', exact: true })
          .locator('.alert-dialog');
        await expect(dialog).toBeVisible();
        await expect(dialog.getByRole('button', { name: 'Cancel', exact: true })).toBeVisible();
        await expect(dialog.getByRole('button', { name: 'Yes, delete account', exact: true })).toBeVisible();
        await expect(dialog.locator('.alert-dialog__close-btn')).toHaveCount(0);
        await expect(dialog.locator('.alert-dialog__secondary-action')).toHaveCount(0);
        await expect(dialog.locator('.alert-dialog__icon-wrapper')).toHaveCount(0);
        await expect(dialog.locator('.alert-dialog__body')).toHaveCount(0);
        await page.keyboard.press('Escape');
        await expect(dialog).toBeVisible();
        await expect(dialog).toHaveScreenshot(`confirmation-${platform.name}-${width}.png`,
          { animations: 'disabled', maxDiffPixelRatio: 0.01 });
        const cancel = dialog.getByRole('button', { name: 'Cancel', exact: true });
        await cancel.hover();
        await expect(cancel).toHaveAttribute('aria-label', 'Cancel');
        await cancel.click();
        await expect(dialog).not.toBeVisible();
        await expect(trigger).toBeFocused();
        await page.getByRole('button', { name: 'Open multi-action dialog', exact: true }).click();
        const multi = page.getByRole('alertdialog', { name: 'What would you like to do?', exact: true })
          .locator('.alert-dialog');
        await expect(multi.getByRole('button', { name: 'Move to archive', exact: true })).toBeVisible();
        await multi.getByRole('button', { name: 'Cancel', exact: true }).click();
        await page.getByRole('button', { name: 'Open dialog with close button', exact: true }).click();
        const closeable = page.getByRole('dialog', { name: 'Keyboard shortcuts', exact: true })
          .locator('.alert-dialog');
        await closeable.getByRole('button', { name: 'Close', exact: true }).click();
        await expect(closeable).not.toBeVisible();
        await page.getByRole('button', { name: 'Open dialog with body content', exact: true }).click();
        const bodyDialog = page.getByRole('alertdialog', { name: 'Delete selected files?', exact: true })
          .locator('.alert-dialog');
        await expect(bodyDialog.getByRole('listitem')).toHaveCount(4);
        await expect(bodyDialog.locator('.alert-dialog__body')).toBeVisible();
        await bodyDialog.getByRole('button', { name: 'Cancel', exact: true }).click();
      });

      test('KPI cards do not mount undeclared slots', async ({ page }) => {
        await page.goto('/highlight');
        const minimal = page.getByRole('region', { name: '', exact: true }).filter({
          has: page.getByText('Total Revenue', { exact: true }),
        });
        await expect(minimal).toBeVisible();
        await expect(minimal.locator('.highlight__footer, .highlight__chart, .highlight__card-header, ' +
          '.highlight__prefix, .highlight__suffix, .highlight__details, .highlight__subheading')).toHaveCount(0);
        await expect(minimal).toHaveScreenshot(`minimal-kpi-${platform.name}-${width}.png`,
          { animations: 'disabled', maxDiffPixelRatio: 0.01 });
        for (const header of await page.locator('.highlight__card-header').all()) {
          for (const slot of await header.locator('.highlight__card-icon, .highlight__card-action').all()) {
            expect(await slot.locator(':scope > *').count()).toBeGreaterThan(0);
          }
        }
      });

      test('inactive overview, artwork and tab components are not mounted', async ({ page }) => {
        await page.goto('/jewellery-inventory-item?id=JW-1001');
        const detail = page.locator('.entity-detail');
        await expect(detail.locator('.entity-detail__cover img')).toHaveCount(1);
        await expect(detail.locator('holon-chartjs')).toHaveCount(0);
        await page.getByRole('tab', { name: 'Valuation', exact: true }).click();
        await expect(detail.locator('holon-chartjs')).toBeVisible();
        await expect(detail.getByRole('img', { name: /^Illustrative price composition:/ })).toBeVisible();
        await expect(detail.getByRole('img', { name: /^Illustrative price composition:/ })).not.toHaveAttribute('tabindex');
        await expect(detail.locator('.entity-detail__overview')).toHaveCount(0);
        await expect(detail.locator('.entity-detail__cover img')).toHaveCount(0);
        await expect(detail.locator('.hstrip')).toHaveCount(0);
        await page.getByRole('tab', { name: 'Certificates', exact: true }).click();
        await expect(detail.locator('holon-chartjs')).toHaveCount(0);
        await expect(page.getByText('Appraisal status', { exact: true })).toHaveCount(0);
        await page.getByRole('tab', { name: 'Overview', exact: true }).click();
        await expect(detail.locator('.entity-detail__overview')).toBeVisible();
        await expect(detail.locator('.entity-detail__cover img')).toHaveCount(1);
        await expect(detail.locator('.hstrip')).toBeVisible();
        await expect(detail.locator('holon-chartjs')).toHaveCount(0);
        await expect(detail.locator('.entity-detail__body-content > .entity-detail__content')).toHaveCount(0);
        await detail.locator('.entity-detail__footer').getByRole('button', { name: 'Price breakdown' }).click();
        const sheet = page.locator('.sheet--open');
        await expect(sheet.getByRole('button', { name: 'Close', exact: true })).toBeVisible();
        await expect(sheet.locator('.sheet__btn-back')).toHaveCount(0);
        await expect(sheet.locator('.sheet__resize-handle')).toHaveCount(0);
        await sheet.getByRole('button', { name: 'Close', exact: true }).click();
        await expect(sheet).toHaveCount(0);
        expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBe(0);
      });
    });
  }
}

test('desktop tab content is also mounted only while selected', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto('/jewellery-inventory-item?id=JW-1001');
  const detail = page.locator('.entity-detail__body');
  await expect(detail.locator('.entity-detail__overview')).toBeVisible();
  await page.getByRole('tab', { name: 'Valuation', exact: true }).click();
  await expect(detail.locator('holon-chartjs')).toBeVisible();
  await expect(detail.locator('.entity-detail__overview')).toHaveCount(0);
  await page.getByRole('tab', { name: 'Overview', exact: true }).click();
  await expect(detail.locator('holon-chartjs')).toHaveCount(0);
  await expect(detail.locator('.entity-detail__overview')).toBeVisible();
});

test('desktop FAB menu retains native keyboard activation and discards closed controls', async ({ page }) => {
  await page.goto('/fab');
  const trigger = page.getByRole('button', { name: 'Actions', exact: true });
  const actions = page.getByRole('group', { name: 'Actions', exact: true });
  await expect(actions).toHaveCount(0);
  await trigger.focus();
  await trigger.press('Enter');
  await expect(actions.getByRole('button', { name: 'Compose', exact: true })).toBeFocused();
  await expect(actions).toBeInViewport({ ratio: 1 });
  await expect(actions).toHaveScreenshot('fab-actions-desktop.png', { animations: 'disabled', maxDiffPixelRatio: 0.01 });
  await page.keyboard.press('Tab');
  await expect(actions.getByRole('button', { name: 'Photo', exact: true })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(actions).toHaveCount(0);
  await expect(trigger).toBeFocused();
});

test('desktop confirmation dialog keeps declared actions and omits unused controls', async ({ page }) => {
  await page.goto('/alert-dialog');
  await page.getByRole('button', { name: 'Open basic dialog', exact: true }).click();
  const dialog = page.getByRole('alertdialog', { name: 'Are you absolutely sure?', exact: true })
    .locator('.alert-dialog');
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Cancel', exact: true })).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Yes, delete account', exact: true })).toBeVisible();
  await expect(dialog.locator('.alert-dialog__close-btn, .alert-dialog__secondary-action, ' +
    '.alert-dialog__icon-wrapper, .alert-dialog__body')).toHaveCount(0);
  await expect(dialog).toHaveScreenshot('confirmation-desktop.png',
    { animations: 'disabled', maxDiffPixelRatio: 0.01 });
  await dialog.getByRole('button', { name: 'Cancel', exact: true }).click();
  await expect(dialog).not.toBeVisible();
});

test('warning confirmation action uses the warning fill', async ({ page }) => {
  await page.goto('/alert-dialog');
  await page.getByRole('button', { name: 'Open Warning', exact: true }).click();
  const action = page.locator('.alert-dialog__action--warning');
  await expect(action).toBeVisible();
  const colors = await action.evaluate(el => ({
    buttonBackground: getComputedStyle(el).getPropertyValue('--vaadin-button-background').trim(),
    warningBackground: getComputedStyle(el).getPropertyValue('--warn').trim()
  }));
  expect(colors.buttonBackground).toBe(colors.warningBackground);
});

test('desktop feedback preserves form controls and distinguishes failed saves', async ({ page }) => {
  await page.goto('/notification');
  await page.getByRole('button', { name: 'Preview save error', exact: true }).click();
  await expect(page.getByText('Customer could not be saved. Check the account details and try again.',
    { exact: true })).toBeVisible();
  await expect(page.locator('vaadin-notification-card')).toHaveScreenshot('save-error-desktop.png',
    { animations: 'disabled', maxDiffPixelRatio: 0.01 });
  await page.getByRole('button', { name: 'Close', exact: true }).click();
  await page.goto('/new-customer-crm');
  const picker = page.getByRole('group', { name: 'Image upload', exact: true });
  await expect(picker.getByRole('button', { name: 'Initials', exact: true })).toBeVisible();
  await expect(picker.getByRole('button', { name: 'Upload logo', exact: true })).toBeVisible();
  await expect(picker.getByRole('alert')).toHaveCount(0);
});
