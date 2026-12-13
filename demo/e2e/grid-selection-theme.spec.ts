import { test, expect } from '@playwright/test';

for (const brand of ['acme', 'agentpay', 'finexy', 'payvora', 'tailadmin']) {
  test(`${brand} grid selection checkboxes fit without changing data-cell padding`, async ({ page }) => {
    await page.addInitScript(brand => {
      localStorage.setItem('vaadin-theme', 'light');
      localStorage.setItem('vaadin-aura-theme', JSON.stringify({
        s: `brand-aura-${brand}.css`, p: {}, f: '',
      }));
    }, brand);
    await page.goto('/crm-customers?as=admin');
    const grid = page.locator('.entity-list vaadin-grid').first();
    const checkbox = grid.getByRole('checkbox', { name: 'Select Row 1', exact: true });
    await expect(checkbox).toBeVisible();

    const auraProperties = await grid.evaluate(element => {
      const style = getComputedStyle(element);
      return Object.fromEntries([
        '--vaadin-grid-background',
        '--vaadin-grid-cell-background-color',
        '--vaadin-grid-cell-padding',
        '--vaadin-grid-header-font-size',
        '--vaadin-grid-header-font-weight',
        '--vaadin-grid-header-text-color',
        '--vaadin-grid-row-hover-background-color',
        '--vaadin-grid-row-selected-background-color',
      ].map(property => [property, style.getPropertyValue(property).trim()]));
    });
    for (const [property, value] of Object.entries(auraProperties)) {
      expect(value, `Expected Aura Grid property ${property} to be set for ${brand}`).not.toBe('');
    }

    const geometry = () => grid.evaluate(element => {
      const cells = [...element.querySelectorAll('vaadin-grid-cell-content')];
      const selection = cells.filter(cell =>
        cell.matches(':has(> vaadin-checkbox:not([has-label]):only-child)'));
      return selection.filter(cell => cell.getBoundingClientRect().width > 0).map(cell => {
        const host = cell.querySelector('vaadin-checkbox')!;
        const box = host.shadowRoot!.querySelector('[part="checkbox"]')!;
        const bounds = cell.getBoundingClientRect();
        const mark = box.getBoundingClientRect();
        const style = getComputedStyle(cell);
        return {
          fits: mark.left >= bounds.left + 3 && mark.right <= bounds.right - 3,
          centred: Math.abs((mark.left + mark.right) / 2 - (bounds.left + bounds.right) / 2) <= 1,
          ellipsis: style.textOverflow === 'ellipsis',
        };
      });
    });
    await expect.poll(async () => {
      const cells = await geometry();
      return cells.length > 1 && cells.every(cell => cell.fits && cell.centred && !cell.ellipsis);
    }).toBe(true);

    const dataCell = grid.locator('vaadin-grid-cell-content')
      .filter({ hasNot: page.locator('vaadin-checkbox') }).filter({ hasText: 'Acme Capital' }).first();
    expect(await dataCell.evaluate(cell => {
      const probe = document.createElement('span');
      probe.style.padding = 'var(--vaadin-grid-cell-padding)';
      cell.append(probe);
      const expected = getComputedStyle(probe).padding;
      probe.remove();
      return getComputedStyle(cell).padding === expected;
    })).toBe(true);

    await checkbox.check();
    await expect(checkbox).toBeChecked();
    expect((await geometry()).every(cell => cell.fits && cell.centred && !cell.ellipsis)).toBe(true);
    await checkbox.uncheck();
    await expect(checkbox).not.toBeChecked();
  });
}
