import { expect, test, type Page } from '@playwright/test';

const brands = ['acme', 'agentpay', 'enterprise', 'finexy', 'gradient', 'inter',
  'lime', 'payvora', 'premium-blue', 'tailadmin', 'velora'];
const platforms = [
  { name: 'ios', userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 Version/17.4 Mobile/15E148 Safari/604.1' },
  { name: 'android', userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36' },
];

async function settled(page: Page) {
  await expect.poll(() => page.evaluate(() =>
    [...document.querySelectorAll<HTMLLinkElement>('link[rel="stylesheet"]')]
      .every(link => link.sheet !== null))).toBe(true);
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all([...document.images].map(image => image.decode()));
  });
  expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
}

test('mounted charts follow generated theme changes without replacing explicit colours', async ({ page }) => {
  await page.goto('/jewellery-inventory-item?id=JW-1001');
  await page.getByRole('tab', { name: 'Valuation', exact: true }).click();
  const chart = page.locator('holon-chartjs');
  type ChartElement = HTMLElement & {
    dataJson: string;
    optionsJson: string;
    _chart: {
      data: { datasets: { backgroundColor: string; borderColor: string }[] };
      options: { color: string; plugins: { title: { color: string }; legend: false } };
    };
  };
  await expect.poll(() => chart.evaluate(element => Boolean((element as ChartElement)._chart))).toBe(true);
  const color = () => chart.evaluate(element => (element as ChartElement)._chart.data.datasets[0].backgroundColor);
  const original = await color();
  await page.evaluate(() => document.documentElement.style.setProperty('--chart-series-1', '#b12569'));
  await expect.poll(color).not.toBe(original);
  const themed = await color();
  await chart.evaluate(element => {
    const component = element as ChartElement;
    const data = JSON.parse(component.dataJson);
    data.datasets[0].backgroundColor = '#224466';
    data.datasets[0].borderColor = '#6688aa';
    component.optionsJson = JSON.stringify({ color: '#334455',
      plugins: { title: { display: true, text: 'Explicit styling', color: '#445566' }, legend: false } });
    component.dataJson = JSON.stringify(data);
  });
  await expect.poll(color).toBe('#224466');
  await page.evaluate(() => {
    document.documentElement.style.setProperty('--chart-series-1', '#105a77');
    document.documentElement.style.setProperty('--text-secondary', '#517580');
  });
  await expect.poll(() => chart.evaluate(element => {
    const config = (element as ChartElement)._chart;
    return { background: config.data.datasets[0].backgroundColor, border: config.data.datasets[0].borderColor,
      text: config.options.color, title: config.options.plugins.title.color, legend: config.options.plugins.legend };
  })).toEqual({ background: '#224466', border: '#6688aa', text: '#334455', title: '#445566', legend: false });
  expect(themed).not.toBe('#224466');
});

for (const platform of platforms) {
  test.describe(`shared mobile presentation ${platform.name}`, () => {
    test.use({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true,
      userAgent: platform.userAgent });

    test('footer preserves secondary actions and scrolls before in-flow decisions', async ({ page }) => {
      await page.goto('/jewellery-inventory-item?id=JW-1001');
      const footer = page.locator('.entity-detail__footer');
      await expect(footer).toBeVisible();
      await settled(page);
      await footer.evaluate(element => {
        const primary = element.querySelector('vaadin-button')!;
        const secondary = document.createElement('vaadin-button');
        secondary.textContent = 'Export record';
        primary.parentElement!.replaceChildren(secondary, primary);
        const decision = document.createElement('div');
        decision.className = 'sab';
        const actions = document.createElement('div');
        actions.className = 'sab__actions';
        const button = document.createElement('vaadin-button');
        button.textContent = 'Additional decision';
        actions.append(button);
        decision.append(actions);
        element.parentElement!.append(decision);
      });
      const primary = footer.getByRole('button', { name: 'Price breakdown', exact: true });
      const secondary = footer.getByRole('button', { name: 'Export record', exact: true });
      expect(await primary.evaluate(element => getComputedStyle(element).backgroundColor))
        .not.toBe(await secondary.evaluate(element => getComputedStyle(element).backgroundColor));
      const decision = page.getByRole('button', { name: 'Additional decision', exact: true });
      await decision.scrollIntoViewIfNeeded();
      const footerBox = (await footer.boundingBox())!;
      const decisionBox = (await decision.boundingBox())!;
      const navigationBox = (await page.locator('.bottom-tab-bar').boundingBox())!;
      expect(await footer.evaluate(element => getComputedStyle(element).position)).toBe('static');
      expect(footerBox.y + footerBox.height).toBeLessThanOrEqual(decisionBox.y);
      expect(decisionBox.y + decisionBox.height).toBeLessThanOrEqual(navigationBox.y);
    });

    for (const brand of brands) {
      for (const scheme of ['light', 'dark']) {
        test(`${brand} ${scheme}`, async ({ page }) => {
          test.setTimeout(90_000);
          const errors: string[] = [];
          page.on('pageerror', error => errors.push(error.message));
          await page.addInitScript(({ brand, scheme }) => {
            localStorage.setItem('vaadin-theme', scheme);
            localStorage.setItem('vaadin-aura-theme', JSON.stringify({
              s: `brand-aura-${brand}.css`, p: {}, f: '',
            }));
          }, { brand, scheme });
          const shot = async (state: string) => {
            await settled(page);
            await expect(page).toHaveScreenshot(`${platform.name}-${brand}-${scheme}-${state}.png`,
              { animations: 'disabled', maxDiffPixelRatio: 0.005 });
          };

          await page.goto('/jewellery-inventory');
          await expect(page.getByRole('textbox', { name: 'Search', exact: true })).toBeVisible();
          await expect(page.locator(`link[data-aura-preset="brand-aura-${brand}.css"]`))
            .toHaveAttribute('media', 'all');
          await expect(page.locator('html')).toHaveAttribute('data-platform', platform.name);
          await expect(page.getByText('Aurora solitaire ring', { exact: true }).filter({ visible: true }))
            .toBeVisible();
          await settled(page);
          const geometry = await page.evaluate(() => {
            const grid = document.querySelector('.entity-list__feed')!.getBoundingClientRect();
            const navigation = document.querySelector('.bottom-tab-bar')!.getBoundingClientRect();
            const card = document.querySelector('.entity-media-card')!.getBoundingClientRect();
            return { documentHeight: document.scrollingElement!.scrollHeight, viewportHeight: innerHeight,
              gridBottom: grid.bottom, navigationTop: navigation.top, gridHeight: grid.height,
              cardLeft: card.left, cardRight: card.right, viewportWidth: innerWidth };
          });
          expect(geometry.documentHeight).toBe(geometry.viewportHeight);
          expect(geometry.gridBottom).toBeLessThanOrEqual(geometry.navigationTop + 1);
          expect(geometry.gridHeight).toBeGreaterThan(300);
          expect(geometry.cardLeft).toBe(16);
          expect(geometry.cardRight).toBe(geometry.viewportWidth - 16);
          await shot('inventory');

          await page.getByRole('link', { name: 'Collection', exact: true }).click();
          await expect(page.getByText('Total retail stock', { exact: true })).toBeVisible();
          await shot('collection');
          expect(await page.locator('.entity-media-card--thumbnail').first()
            .evaluate(element => element.getBoundingClientRect().height)).toBeLessThanOrEqual(128);
          await page.getByText('Aurora solitaire ring', { exact: true }).filter({ visible: true }).click();
          await expect(page.getByRole('tab', { name: 'Overview', exact: true })).toBeVisible();
          const footer = page.locator('.entity-detail__footer');
          await expect(footer.getByRole('button', { name: 'Price breakdown', exact: true })).toBeVisible();
          await shot('detail');

          await page.getByRole('tab', { name: 'Valuation', exact: true }).click();
          await expect(page.locator('canvas')).toBeVisible();
          await expect.poll(() => page.locator('holon-chartjs').evaluate(element =>
            Boolean((element as HTMLElement & { _chart?: object })._chart))).toBe(true);
          const values = await page.locator('.highlight__value').allTextContents();
          expect(values.some(value => value.includes('...') || value.includes('\u2026'))).toBe(false);
          expect(await page.locator('.highlight__value').evaluateAll(elements =>
            elements.every(element => element.scrollWidth <= element.clientWidth))).toBe(true);
          await shot('valuation');

          await footer.getByRole('button', { name: 'Price breakdown', exact: true }).click();
          await expect(page.getByRole('dialog')).toBeVisible();
          await shot('sheet');
          await page.getByRole('button', { name: 'Close breakdown', exact: true }).click();
          await expect(page.getByRole('dialog')).not.toBeVisible();
          expect(errors).toEqual([]);
        });
      }
    }
  });
}
