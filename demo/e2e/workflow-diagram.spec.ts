import { expect, test, type Page } from '@playwright/test';

async function verifyDiagram(page: Page, name: string) {
  await page.goto('/flow-stepper', { waitUntil: 'domcontentloaded' });
  const diagram = page.locator('.workflow-diagram');
  await expect(diagram).toBeVisible();
  await expect(diagram.locator('.workflow-diagram__node')).toHaveCount(7);
  await expect(diagram.locator('.workflow-diagram__line')).toHaveCount(7);
  await expect(diagram.locator('.workflow-diagram__arrow')).toHaveCount(7);
  await expect(diagram.locator('.workflow-diagram__port')).toHaveCount(0);
  await expect(diagram.locator('.workflow-diagram__line--dashed')).toHaveCount(2);
  await expect(diagram.locator('.workflow-diagram__label.workflow-diagram__link--error'))
    .toHaveText('No: invite alternatives');
  await expect(diagram.locator('g.workflow-diagram__link--error .workflow-diagram__line'))
    .toHaveClass(/workflow-diagram__line--dashed/);
  await expect(diagram.locator('[aria-current="step"]')).toContainText('Awaiting quotes');
  const currentState = diagram.locator('.workflow-diagram__node--current .workflow-diagram__state');
  expect(await currentState.evaluate(node => getComputedStyle(node, '::before').animationName))
    .toBe('workflow-current-pulse');
  const completedState = diagram.locator('.workflow-diagram__node--complete .workflow-diagram__state');
  expect(await completedState.evaluate(node => {
    const marker = getComputedStyle(node, '::before');
    return marker.borderRightStyle === 'solid' && marker.borderBottomStyle === 'solid'
      && marker.borderRightColor === getComputedStyle(node).color && marker.transform !== 'none';
  })).toBe(true);
  await page.emulateMedia({ reducedMotion: 'reduce' });
  expect(await currentState.evaluate(node => getComputedStyle(node, '::before').animationName)).toBe('none');
  await page.emulateMedia({ reducedMotion: 'no-preference' });
  await expect(diagram.locator('.workflow-diagram__relationships [role="listitem"]')).toHaveCount(7);
  await expect(diagram.locator('.workflow-diagram__guide')).toContainText('You are here: Awaiting quotes');
  await expect(diagram.locator('.workflow-diagram__guide')).toContainText('What happens next');
  await expect(diagram.locator('.workflow-diagram__guide')).toContainText('At the deadline: Enough quotes?');
  const decision = diagram.locator('.workflow-diagram__node--decision');
  await expect(decision).toContainText('Yes: Compare quotes');
  await expect(decision).toContainText('No: invite alternatives: Request more quotes');
  await expect(diagram.locator('.workflow-diagram__line').first()).toHaveAttribute('d', /^M.+/);

  expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
  expect(await diagram.locator('.workflow-diagram__node').evaluateAll(nodes =>
    nodes.filter(node => node.scrollHeight > node.clientHeight).map(node => node.textContent),
  )).toEqual([]);
  expect(await diagram.locator('svg').evaluate(svg => svg.namespaceURI)).toBe('http://www.w3.org/2000/svg');
  expect(await diagram.evaluate(root => {
    const cards = [...root.querySelectorAll('.workflow-diagram__node')].map(node => node.getBoundingClientRect());
    return [...root.querySelectorAll('.workflow-diagram__label')].filter(label => {
      const box = label.getBoundingClientRect();
      return cards.some(card => box.left < card.right && box.right > card.left
        && box.top < card.bottom && box.bottom > card.top);
    }).map(label => label.textContent);
  })).toEqual([]);

  await diagram.screenshot({ path: `target/workflow-shots/${name}.png`, animations: 'disabled' });

  const viewport = diagram.locator('.workflow-diagram__viewport');
  const vertical = await diagram.getAttribute('data-layout') === 'vertical';
  if (vertical) {
    expect(await viewport.evaluate(v => v.scrollWidth - v.clientWidth)).toBeLessThanOrEqual(0);
    const boxes = await diagram.locator('.workflow-diagram__node').evaluateAll(nodes =>
      nodes.map(n => { const b = n.getBoundingClientRect(); return { x: b.x, y: b.y, bottom: b.bottom }; }),
    );
    for (let i = 1; i < boxes.length; i++) {
      expect(boxes[i].x).toBeCloseTo(boxes[0].x, 0);
      expect(boxes[i].y).toBeGreaterThan(boxes[i - 1].bottom);
    }
    const last = diagram.locator('.workflow-diagram__node').last();
    await last.scrollIntoViewIfNeeded();
    await expect(last).toBeInViewport();
    await last.screenshot({ path: `target/workflow-shots/${name}-last-node.png` });
  } else if (await viewport.evaluate(v => v.scrollWidth > v.clientWidth)) {
    await viewport.focus();
    await viewport.press('ArrowRight');
    await expect.poll(() => viewport.evaluate(v => v.scrollLeft)).toBeGreaterThan(0);
    await viewport.evaluate(v => { v.scrollLeft = v.scrollWidth; });
    await expect(diagram.locator('.workflow-diagram__node', { hasText: 'Purchase order' })).toBeInViewport();
  }
}

for (const platform of [
  {
    name: 'ios',
    userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1',
  },
  {
    name: 'android',
    userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36',
  },
]) {
  for (const width of [320, 375, 390]) {
    test.describe(`workflow ${platform.name} ${width}`, () => {
      test.use({
        viewport: { width, height: 844 },
        isMobile: true,
        hasTouch: true,
        userAgent: platform.userAgent,
      });

      test('vertical nodes, conditional branches, and guidance', async ({ page }) => {
        await verifyDiagram(page, `${platform.name}-${width}`);
        await expect(page.locator('.workflow-diagram')).toHaveAttribute('data-layout', 'vertical');
        await page.getByRole('button', { name: 'Horizontal diagram', exact: true }).click();
        await expect(page.locator('.workflow-diagram')).toHaveAttribute('orientation', 'horizontal');
        await expect(page.locator('.workflow-diagram')).toHaveAttribute('data-layout', 'vertical');
      });
    });
  }
}

test.describe('workflow desktop', () => {
  test.use({ viewport: { width: 1680, height: 1050 } });

  test('nodes, branch, and next action', async ({ page }) => {
    await verifyDiagram(page, 'desktop');
    const diagram = page.locator('.workflow-diagram');
    await expect(diagram).toHaveAttribute('data-layout', 'horizontal');
    const paths = await diagram.locator('.workflow-diagram__line').evaluateAll(lines =>
      lines.map(line => line.getAttribute('d')!));
    expect(paths.every(path => !path.includes('C'))).toBe(true);
    for (const path of paths.slice(0, 5)) {
      const coordinates = path.match(/-?\d+(?:\.\d+)?/g)!.map(Number);
      expect(coordinates).toHaveLength(4);
      expect(coordinates[1]).toBe(coordinates[3]);
    }
    await diagram.evaluate(d => { d.querySelector('.workflow-diagram__node').setAttribute('data-identity-check', 'same-node'); });
    await page.getByRole('button', { name: 'Vertical diagram', exact: true }).click();
    await expect(diagram).toHaveAttribute('orientation', 'vertical');
    await expect(diagram).toHaveAttribute('data-layout', 'vertical');
    await expect(diagram.locator('[data-identity-check]')).toHaveCount(1);
    await diagram.screenshot({ path: 'target/workflow-shots/desktop-vertical.png', animations: 'disabled' });
    await page.getByRole('button', { name: 'Horizontal diagram', exact: true }).click();
    await expect(diagram).toHaveAttribute('data-layout', 'horizontal');
    await page.setViewportSize({ width: 390, height: 844 });
    await expect(diagram).toHaveAttribute('data-layout', 'vertical');
    await expect(diagram.locator('[data-identity-check]')).toHaveCount(1);
    await page.setViewportSize({ width: 1680, height: 1050 });
    await expect(diagram).toHaveAttribute('data-layout', 'horizontal');
    const reminder = page.getByRole('button', { name: 'Send reminder to 2 suppliers' });
    await reminder.click();
    await expect(reminder).toBeDisabled();
    await expect(page.getByText('Demo only: the CRM would send reminders to the two suppliers who have not replied.')).toBeVisible();
    await expect(page.locator('.workflow-diagram [aria-current="step"]')).toContainText('Awaiting quotes');
  });

  test.describe('workflow theme boundaries', () => {
    test.use({ viewport: { width: 1680, height: 1050 } });

    test('cards retain contrasting boundaries in every preset and colour scheme', async ({ page }) => {
      test.setTimeout(600_000);
      await page.goto('/flow-stepper');
      const appearance = page.locator('vaadin-button')
        .filter({ has: page.locator('vaadin-icon[src$="/lucide/palette.svg"]') });
      const openGallery = async () => {
        await appearance.click();
        await page.getByRole('menuitem', { name: 'Appearance', exact: true }).click();
        await expect(page.getByRole('radio', { name: 'Lime Brand file', exact: true })).toBeVisible();
      };
      await openGallery();
      const brands = await page.getByRole('radio').allTextContents();
      expect(brands.filter(brand => brand.includes('Brand file'))).toHaveLength(11);
      for (let index = 0; index < brands.length; index++) {
        const brand = brands[index].trim();
        if (index > 0) await openGallery();
        await page.getByRole('radio').nth(index).click();
        await page.getByRole('button', { name: 'Apply', exact: true }).click();
        for (const scheme of ['Light', 'Dark', 'Mixed']) {
          await appearance.click();
          await page.getByRole('menuitem', { name: scheme, exact: true }).click();
          await expect(page.locator('html')).toHaveAttribute('data-color-scheme', scheme.toLowerCase());
          await page.mouse.move(0, 0);
          const boundaries = await page.locator('.workflow-diagram__node, .workflow-diagram__guide').evaluateAll(nodes => {
            const context = document.createElement('canvas').getContext('2d')!;
            const luminance = (color: string) => {
              context.fillStyle = color;
              context.fillRect(0, 0, 1, 1);
              const rgb = [...context.getImageData(0, 0, 1, 1).data].slice(0, 3).map(v => {
                const s = v / 255;
                return s <= 0.04045 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4;
              });
              return rgb[0] * 0.2126 + rgb[1] * 0.7152 + rgb[2] * 0.0722;
            };
            return nodes.map(node => {
              const style = getComputedStyle(node);
              const border = luminance(style.borderTopColor), background = luminance(style.backgroundColor);
              return {
                widths: [style.borderTopWidth, style.borderRightWidth, style.borderBottomWidth, style.borderLeftWidth]
                  .map(parseFloat),
                alpha: (() => {
                  context.fillStyle = style.borderTopColor;
                  context.fillRect(0, 0, 1, 1);
                  return context.getImageData(0, 0, 1, 1).data[3];
                })(),
                contrast: (Math.max(border, background) + 0.05) / (Math.min(border, background) + 0.05),
              };
            });
          });
          for (const boundary of boundaries) {
            for (const width of boundary.widths) expect(width, `${brand} ${scheme}`).toBeGreaterThanOrEqual(1.5);
            expect(boundary.alpha, `${brand} ${scheme}`).toBe(255);
            expect(boundary.contrast, `${brand} ${scheme}`).toBeGreaterThanOrEqual(3);
          }
          const diagram = page.locator('.workflow-diagram');
          await diagram.scrollIntoViewIfNeeded();
          await diagram.screenshot({
            path: `target/workflow-shots/theme-${index}-${scheme.toLowerCase()}.png`, animations: 'disabled',
          });
          await page.getByRole('button', { name: 'Vertical diagram', exact: true }).click();
          await expect(diagram).toHaveAttribute('data-layout', 'vertical');
          await diagram.locator('.workflow-diagram__node').last().scrollIntoViewIfNeeded();
          await expect(diagram.locator('.workflow-diagram__node').last()).toBeInViewport();
          await page.getByRole('button', { name: 'Horizontal diagram', exact: true }).click();
          await expect(diagram).toHaveAttribute('data-layout', 'horizontal');
        }
      }
    });
  });

});

test.describe('workflow constrained desktop container', () => {
  test.use({ viewport: { width: 1000, height: 900 } });

  test('available width forces vertical without a phone user agent', async ({ page }) => {
    await verifyDiagram(page, 'narrow-container');
    await expect(page.locator('.workflow-diagram')).toHaveAttribute('data-layout', 'vertical');
  });
});
