import { expect, test } from '@playwright/test';

const MOBILE_VIEWPORTS = [320, 390];
const PLATFORMS = [
  {
    name: 'ios',
    userAgent:
      'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1',
  },
  {
    name: 'android',
    userAgent:
      'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36',
  },
];

for (const platform of PLATFORMS) {
  test.describe(`Kanban mobile layout on ${platform.name}`, () => {
    test.use({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
      deviceScaleFactor: 2,
      userAgent: platform.userAgent,
    });

    for (const width of MOBILE_VIEWPORTS) {
      test(`lanes stay swipeable without page overflow at ${width}px`, async ({ page }) => {
        await page.setViewportSize({ width, height: 844 });
        await page.goto('/kanban-board', { waitUntil: 'domcontentloaded' });
        await expect(page.getByRole('heading', { name: 'KanbanBoard' })).toBeVisible();
        await expect(page.getByText(
          'A drag-and-drop board with configurable lanes, card actions, comments, filters and lazy loading.',
        )).toBeVisible();

        const layout = await page.locator('.kanban-board-columns').first().evaluate((element) => {
          const columns = [...element.children];
          return {
            viewportWidth: window.innerWidth,
            documentWidth: document.documentElement.scrollWidth,
            clientWidth: element.clientWidth,
            scrollWidth: element.scrollWidth,
            first: columns[0]?.getBoundingClientRect().toJSON(),
            second: columns[1]?.getBoundingClientRect().toJSON(),
            container: element.getBoundingClientRect().toJSON(),
          };
        });

        expect(layout.documentWidth).toBeLessThanOrEqual(layout.viewportWidth);
        expect(layout.scrollWidth).toBeGreaterThan(layout.clientWidth);
        expect(layout.first).toBeDefined();
        expect(layout.second).toBeDefined();
        expect(Math.abs(layout.first!.top - layout.second!.top)).toBeLessThan(2);
        expect(layout.second!.left).toBeLessThan(layout.container.right);
      });
    }
  });
}

test('Kanban lanes fit the desktop content width when space allows', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto('/kanban-board', { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { name: 'KanbanBoard' })).toBeVisible();

  const layout = await page.locator('.kanban-board-columns').first().evaluate((element) => ({
    clientWidth: element.clientWidth,
    scrollWidth: element.scrollWidth,
    columns: [...element.children].map((column) => column.getBoundingClientRect().width),
  }));

  expect(layout.scrollWidth).toBeLessThanOrEqual(layout.clientWidth + 1);
  expect(layout.columns).toHaveLength(4);
});
