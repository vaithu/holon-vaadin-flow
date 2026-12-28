import { test, expect } from '@playwright/test';

test('Acme light sidebar uses the brand background for the current route', async ({ page }) => {
  await page.addInitScript(() => {
    localStorage.setItem('vaadin-theme', 'light');
    localStorage.setItem('vaadin-aura-theme', JSON.stringify({
      s: 'brand-aura-acme.css', p: {}, f: '',
    }));
  });
  await page.goto('/crm-customers?as=manager');
  const item = page.locator('.sidenav-host vaadin-side-nav-item[current]')
    .filter({ hasText: 'CRM Customers' });
  await expect(item).toBeVisible();
  await expect.poll(() => item.evaluate(element => {
    const probe = document.createElement('span');
    probe.style.backgroundColor = 'var(--sidebar-active-bg)';
    element.append(probe);
    const expected = getComputedStyle(probe).backgroundColor;
    probe.remove();
    const content = element.shadowRoot!.querySelector('[part="content"]')!;
    return {
      expected,
      actual: getComputedStyle(content).backgroundColor,
    };
  })).toEqual({ expected: 'rgb(230, 241, 251)', actual: 'rgb(230, 241, 251)' });
});
