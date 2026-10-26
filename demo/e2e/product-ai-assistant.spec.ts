/**
 * product-ai-assistant.spec.ts
 *
 * Visual smoke test for ProductAIAssistantDemoView: a ListingBundle<Product> grid
 * paired with an on-demand AIAssistant right pane (DatastoreAIController tools
 * Product_search / Product_stats).
 *
 * Captures three stable states:
 *   1. Initial load — grid visible, AI pane collapsed.
 *   2. AI pane opened via the "AI Assistant" toggle button.
 *   3. After typing a question into the assistant's message input.
 */
import { test, expect } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const OUT = path.resolve(HERE, 'gallery');

test('ProductAIAssistantDemoView — grid + on-demand AI pane', async ({ page }) => {
  fs.mkdirSync(OUT, { recursive: true });

  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto('/product-ai-assistant');

  // 1. Wait for the grid to be fully rendered.
  await page.waitForSelector('vaadin-grid', { timeout: 30_000 });
  await page.waitForTimeout(800);
  await page.screenshot({ path: path.join(OUT, 'product-ai-assistant-1-initial.png') });

  // 2. Open the AI pane.
  const toggle = page.getByRole('button', { name: 'AI Assistant' });
  await expect(toggle).toBeVisible();
  await toggle.click();

  // The assistant renders a vaadin-message-input once the pane becomes visible.
  await page.waitForSelector('vaadin-message-input', { timeout: 15_000 });
  await page.waitForTimeout(800);
  await page.screenshot({ path: path.join(OUT, 'product-ai-assistant-2-pane-open.png') });

  // 3. Type a question into the assistant's message input (do not submit —
  // no real LLM key is configured in this environment, so no response is expected).
  const messageInput = page.locator('vaadin-message-input input, vaadin-message-input textarea').first();
  await messageInput.fill('Find products in the Electronics category');
  await page.waitForTimeout(400);
  await page.screenshot({ path: path.join(OUT, 'product-ai-assistant-3-typed-question.png') });
});
