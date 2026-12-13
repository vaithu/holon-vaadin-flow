import { expect, test, type Locator, type Page } from '@playwright/test';

const IOS_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1';
const ANDROID_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36';

async function open(page: Page) {
  await page.goto('/access-control', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { name: 'Roles, permissions & data model', exact: true }))
    .toBeVisible({ timeout: 60000 });
  await expect(page.locator('.access-control-editor__section')).toHaveCount(5);
  await expect(page.locator('.sidenav-host vaadin-side-nav-item[current]'))
    .toContainText('Access Control Editor');
}

async function noOverflow(page: Page) {
  expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
}

async function grant(page: Page, label: string, value: string) {
  await page.getByLabel(label, { exact: true }).click();
  await page.getByRole('option', { name: value, exact: true }).click();
}

async function serverClick(page: Page, button: Locator) {
  const response = page.waitForResponse(response =>
    response.request().method() === 'POST' && response.url().includes('v-r=uidl'));
  await button.click();
  await (await response).finished();
  await page.waitForFunction(() => {
    const vaadin = (window as Window & {
      Vaadin?: { Flow?: { clients?: Record<string, { isActive(): boolean }> } };
    }).Vaadin;
    return vaadin?.Flow?.clients
      && Object.values(vaadin.Flow.clients).every(client => !client.isActive());
  }, undefined, { timeout: 60000 });
}

async function snapshot(page: Page, name: string) {
  await expect(page.getByText('Access definition saved in demo memory.', { exact: true })).not.toBeVisible();
  await page.mouse.move(0, 0);
  await expect(page).toHaveScreenshot(name, { animations: 'disabled' });
}

for (const platform of [
  { name: 'ios', userAgent: IOS_UA },
  { name: 'android', userAgent: ANDROID_UA },
] as const) {
  for (const width of [320, 375, 390]) {
    test.describe(`access policy ${platform.name} ${width}`, () => {
      test.setTimeout(180000);
      test.use({
        viewport: { width, height: 844 }, isMobile: true, hasTouch: true,
        deviceScaleFactor: 2, userAgent: platform.userAgent,
      });

      test('keeps all five mockup sections and edits from Panel headers', async ({ page }) => {
        await open(page);
        const editor = page.locator('.access-control-editor');
        await expect(editor.locator('.access-control-editor__rung')).toHaveCount(10);
        await expect(editor.locator('.access-control-editor__edit-body:visible')).toHaveCount(0);
        expect(await editor.getByRole('button', { name: /^Edit / }).evaluateAll(buttons =>
          buttons.every(button => button.closest('.material-header') !== null))).toBe(true);
        await noOverflow(page);
        await snapshot(page, `policy-hierarchy-${platform.name}-${width}.png`);

        await page.getByRole('button', { name: 'Edit Tenant roles', exact: true }).click();
        await expect(page.getByLabel('Role name', { exact: true }).first()).toHaveAttribute('readonly', '');
        await page.getByLabel('Role name', { exact: true }).nth(3).fill('Contributor');
        await noOverflow(page);
        await serverClick(page, editor.getByRole('button', { name: 'Done', exact: true }).first());
        await expect(page.locator('.access-control-editor__rung').filter({ hasText: 'Contributor' })).toBeVisible();
        await grant(page, 'View the users list - Contributor', 'Team');
        await expect(page.getByRole('button', { name: 'Save changes', exact: true })).toBeEnabled();
        await serverClick(page, page.getByRole('button', { name: 'Save changes', exact: true }));
        await expect(page.getByRole('button', { name: 'Save changes', exact: true })).toBeDisabled();
        await serverClick(page, page.getByRole('button', { name: 'Reload saved policy' }));
        await expect(page.getByLabel('View the users list - Contributor', { exact: true }))
          .toHaveText('Team');
        await page.locator('.access-control-editor__comparison').first().evaluate(element => { element.scrollLeft = 0; });
        await page.locator('[data-section="02"]').evaluate(element => element.scrollIntoView({ block: 'start' }));
        await snapshot(page, `policy-matrix-${platform.name}-${width}.png`);
        await noOverflow(page);

        await page.locator('[data-section="04"]').evaluate(element => element.scrollIntoView({ block: 'start' }));
        await expect(page.getByRole('heading', { name: 'Contributor scopes', exact: true })).toBeAttached();
        await snapshot(page, `policy-scopes-${platform.name}-${width}.png`);
        await page.locator('[data-section="05"]').evaluate(element => element.scrollIntoView({ block: 'start' }));
        await snapshot(page, `policy-plans-${platform.name}-${width}.png`);
        await page.getByRole('button', { name: 'Edit Plans', exact: true }).click();
        await page.getByLabel('Seat cap', { exact: true }).nth(1).fill('12');
        await noOverflow(page);
        await serverClick(page, page.getByRole('button', { name: 'Cancel', exact: true }));
        await page.getByRole('button', { name: 'Edit Plans', exact: true }).click();
        await expect(page.getByLabel('Seat cap', { exact: true }).nth(1)).toHaveValue('10');
      });
    });
  }
}

test.describe('access policy desktop', () => {
  test.use({ viewport: { width: 1440, height: 1000 } });

  test('matches the five mockup regions with semantic Panels and matrices', async ({ page }) => {
    await open(page);
    await noOverflow(page);
    await expect(page.locator('.access-control-editor__comparison')).toHaveCount(2);
    await expect(page.locator('.access-control-editor__comparison').first().locator('tbody tr[data-capability]'))
      .toHaveCount(16);
    await expect(page.locator('.access-control-editor__comparison').nth(1).locator('tbody tr[data-capability]'))
      .toHaveCount(12);
    for (const section of ['01', '02', '03', '04', '05']) {
      const region = page.locator(`[data-section="${section}"]`);
      await expect(region).toHaveClass(/iyen-panel/);
      await region.evaluate(element => element.scrollIntoView({ block: 'start' }));
      await snapshot(page, `policy-section-${section}-desktop.png`);
    }
    const table = page.locator('.access-control-editor__comparison').first();
    expect(await table.evaluate(element => element.scrollWidth - element.clientWidth)).toBeLessThanOrEqual(1);
  });

  test('stages and saves scopes, plans and lifecycle rules', async ({ page }) => {
    await open(page);
    await page.getByRole('button', { name: 'Edit Scope definitions', exact: true }).click();
    await page.getByLabel('Scope name', { exact: true }).nth(7).fill('Personal records');
    await page.getByRole('button', { name: 'Edit Plans', exact: true }).click();
    await page.getByLabel('Monthly base', { exact: true }).nth(1).fill('140.50');
    await page.getByRole('button', { name: 'Edit Seat lifecycle', exact: true }).click();
    await page.getByLabel('Rule description', { exact: true }).first().fill('An invitation holds a seat for seven days.');
    await page.getByRole('button', { name: 'Save changes', exact: true }).click();
    await expect(page.getByRole('button', { name: 'Save changes', exact: true })).toBeDisabled();
    await serverClick(page, page.getByRole('button', { name: 'Reload saved policy' }));
    await page.getByRole('button', { name: 'Edit Plans', exact: true }).click();
    await expect(page.getByLabel('Monthly base', { exact: true }).nth(1)).toHaveValue('140.50');
    await expect(page.locator('.access-control-editor__vocabulary-table')).toContainText('Personal records');
    await expect(page.locator('.access-control-editor__rules-summary')).toContainText('seven days');
  });

  test('rejects invalid plan limits without dropping the entered values', async ({ page }) => {
    await open(page);
    await page.getByRole('button', { name: 'Edit Plans', exact: true }).click();
    await page.getByLabel('Seat cap', { exact: true }).nth(1).fill('2');
    await page.getByRole('button', { name: 'Save changes', exact: true }).click();
    await expect(page.locator('.access-control-editor__actions').getByRole('alert'))
      .toContainText('Included seats must be between zero and the positive seat cap');
    await expect(page.getByLabel('Seat cap', { exact: true }).nth(1)).toHaveValue('2');
    await serverClick(page, page.getByRole('button', { name: 'Cancel', exact: true }));
    await page.getByRole('button', { name: 'Edit Plans', exact: true }).click();
    await expect(page.getByLabel('Seat cap', { exact: true }).nth(1)).toHaveValue('10');
  });

  test('preserves the draft when the application rejects a stale version', async ({ page }) => {
    await open(page);
    await page.getByRole('button', { name: 'Edit Tenant roles', exact: true }).click();
    await page.getByLabel('Role name', { exact: true }).nth(3).fill('Contributor');
    await page.getByRole('button', { name: 'Simulate another admin saving' }).click();
    await page.getByRole('button', { name: 'Save changes', exact: true }).click();
    await expect(page.locator('.access-control-editor__actions').getByRole('alert'))
      .toHaveText('Another admin changed this policy. Reload the saved policy before editing.');
    await expect(page.getByLabel('Role name', { exact: true }).nth(3)).toHaveValue('Contributor');
    await serverClick(page, page.getByRole('button', { name: 'Reload saved policy' }));
    await page.getByRole('button', { name: 'Edit Tenant roles', exact: true }).click();
    await expect(page.getByLabel('Role name', { exact: true }).nth(3)).toHaveValue('Member');
  });

  test('retains protected definitions and application validation', async ({ page }) => {
    await open(page);
    await page.getByRole('button', { name: 'Edit Tenant roles', exact: true }).click();
    await expect(page.getByLabel('Role name', { exact: true }).first()).toHaveAttribute('readonly', '');
    await expect(page.getByRole('button', { name: 'Remove group', exact: true }).first()).toBeDisabled();
    await page.getByRole('button', { name: 'Remove role', exact: true }).nth(3).click();
    await page.getByRole('button', { name: 'Save changes', exact: true }).click();
    await expect(page.locator('.access-control-editor__actions').getByRole('alert'))
      .toHaveText('Member is assigned to demo staff. Reassign them before deleting this role.');
    await serverClick(page, page.getByRole('button', { name: 'Cancel', exact: true }));
    await grant(page, "Change a user's role - Owner", 'No access');
    await page.getByRole('button', { name: 'Save changes', exact: true }).click();
    await expect(page.locator('.access-control-editor__actions').getByRole('alert'))
      .toContainText('Keep at least one role with full access');
  });

  test('filters capabilities without changing policy state', async ({ page }) => {
    await open(page);
    await page.getByLabel('Search capabilities', { exact: true }).first().fill('records:export');
    await expect(page.locator('[data-capability="records:export"]')).toBeVisible();
    await expect(page.locator('[data-capability="users:invite"]')).toBeHidden();
    await page.getByLabel('Filter category', { exact: true }).first().fill('not a category');
    await expect(page.locator('[data-capability="records:export"]')).toBeHidden();
    await expect(page.getByRole('button', { name: 'Save changes', exact: true })).toBeDisabled();
  });
});
