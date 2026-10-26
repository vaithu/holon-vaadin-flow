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
  // CPU-only local Ollama inference + tool-calling round trip can take well over a minute.
  test.setTimeout(300_000);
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

  // 3. Type a question into the assistant's message input.
  const messageInput = page.locator('vaadin-message-input input, vaadin-message-input textarea').first();
  await messageInput.fill('Find products in the Electronics category');
  await page.waitForTimeout(400);
  await page.screenshot({ path: path.join(OUT, 'product-ai-assistant-3-typed-question.png') });

  // 4. Submit and wait for the assistant's (streamed) reply to appear, backed by a
  // real local Ollama model (qwen2.5:7b) — see application.properties (spring.ai.ollama.*).
  // CPU-only local inference + tool-calling round trip is slow, so poll generously.
  await messageInput.press('Enter');
  await page.waitForSelector('vaadin-message-list vaadin-message', { timeout: 10_000 });

  // While the response streams, the "Stop" button must appear and the input must be disabled —
  // this is the custom busy-state wiring (CancellableLLMProvider + withRequestListener), since
  // AIOrchestrator has no built-in cancellation UI.
  const stopButton = page.getByRole('button', { name: 'Stop' });
  await expect(stopButton).toBeVisible({ timeout: 10_000 });
  await page.screenshot({ path: path.join(OUT, 'product-ai-assistant-4-stop-button-visible.png') });

  await expect(page.getByText('Typing\u2026')).toHaveCount(0, { timeout: 180_000 });
  await expect(stopButton).toBeHidden({ timeout: 30_000 });
  await page.waitForTimeout(500);
  await page.screenshot({ path: path.join(OUT, 'product-ai-assistant-5-assistant-reply.png') });

  // 5. Ask a plain-language count question — this used to be misread by the small llama3.2:3b
  // model (it would echo the tool-call JSON as chat text instead of invoking the tool); with
  // qwen2.5:7b and the strengthened system prompt it should call Product_stats correctly.
  await messageInput.fill('how many products here?');
  await messageInput.press('Enter');
  await expect(stopButton).toBeVisible({ timeout: 10_000 });
  await expect(page.getByText('Typing\u2026')).toHaveCount(0, { timeout: 180_000 });
  await expect(stopButton).toBeHidden({ timeout: 30_000 });
  await page.waitForTimeout(500);

  const transcript = await page.locator('vaadin-message-list').innerText();
  expect(transcript).not.toContain('"name"'); // no raw tool-call JSON leaking into the chat text
  await page.screenshot({ path: path.join(OUT, 'product-ai-assistant-6-count-question.png') });

  // 6. Verify the message list scrolls independently while the input bar stays pinned at the
  // bottom of the panel (ChatGPT/Claude-style sticky layout).
  const messagesArea = page.locator('.product-ai-demo__messages');
  const overflowY = await messagesArea.evaluate((el) => getComputedStyle(el).overflowY);
  expect(overflowY).toBe('auto');
});
