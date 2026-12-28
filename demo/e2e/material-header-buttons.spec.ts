import { test, expect } from '@playwright/test';
import { fileURLToPath } from 'node:url';

test('shell styles only default trailing header buttons', async ({ page }) => {
  await page.goto('/');
  await page.evaluate(() => customElements.whenDefined('vaadin-button'));
  await page.addStyleTag({
    path: fileURLToPath(new URL('../../core/src/main/resources/META-INF/resources/vaadin-shell-theme.css', import.meta.url)),
  });
  await page.evaluate(() => {
    const fixture = document.createElement('div');
    fixture.id = 'header-button-fixture';
    fixture.innerHTML = `
      <div class="material-header__trailing">
        <vaadin-button id="default-action">A</vaadin-button>
        <vaadin-button id="icon-action" theme="icon">B</vaadin-button>
        <vaadin-button id="disabled-action" disabled>C</vaadin-button>
        ${['primary', 'error', 'success', 'warning', 'contrast', 'tertiary', 'tertiary-inline']
          .map(theme => `<vaadin-button id="${theme}-action" theme="${theme}">Action</vaadin-button>`).join('')}
        <div><vaadin-button id="nested-action">Nested</vaadin-button></div>
      </div>
      <vaadin-button id="outside-action">Outside</vaadin-button>`;
    document.body.append(fixture);
  });

  for (const id of ['default-action', 'icon-action', 'disabled-action']) {
    const button = page.locator(`#header-button-fixture #${id}`);
    await expect(button).toHaveCSS('height', '34px');
    await expect(button).toHaveCSS('width', '34px');
    await expect(button).toHaveCSS('border-radius', '7px');
    await expect(button).toHaveCSS('border-top-width', '1px');
    await expect(button).toHaveCSS('box-shadow', 'none');
  }
  await expect(page.locator('#default-action')).toHaveCSS('cursor', 'pointer');
  await expect(page.locator('#disabled-action')).not.toHaveCSS('cursor', 'pointer');

  const colors = await page.locator('#default-action').evaluate(button => {
    const style = getComputedStyle(button);
    const probe = document.createElement('span');
    button.append(probe);
    const resolved = (token: string) => {
      probe.style.color = `var(${token})`;
      return getComputedStyle(probe).color;
    };
    const result = {
      border: style.borderTopColor, background: style.backgroundColor, color: style.color,
      expectedBorder: resolved('--zinc-200'), expectedBackground: resolved('--surface-0'),
      expectedColor: resolved('--text-secondary'),
    };
    probe.remove();
    return result;
  });
  expect(colors.border).toBe(colors.expectedBorder);
  expect(colors.background).toBe(colors.expectedBackground);
  expect(colors.color).toBe(colors.expectedColor);

  for (const id of ['primary', 'error', 'success', 'warning', 'contrast', 'tertiary', 'tertiary-inline', 'nested', 'outside']) {
    await expect(page.locator(`#${id}-action`)).not.toHaveCSS('width', '34px');
  }
});
