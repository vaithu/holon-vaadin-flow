import { defineConfig, devices } from '@playwright/test';

/**
 * Responsive end-to-end tests for the Dashboard demo (spring-boot test app).
 *
 * Start the demo first (see documentation/component-reference/dashboard.md), then:
 *   APP_URL=http://localhost:8080 npx playwright test -c spring-boot/src/test/e2e
 */
export default defineConfig({
  testDir: '.',
  timeout: 60_000,
  expect: {
    timeout: 15_000,
    toHaveScreenshot: { maxDiffPixelRatio: 0.01, animations: 'disabled' },
  },
  fullyParallel: true,
  workers: process.env.CI ? 2 : 4,
  retries: process.env.CI ? 1 : 0,
  reporter: [['list']],
  snapshotPathTemplate: '../resources/e2e-snapshots/{testFilePath}/{arg}{ext}',
  outputDir: '../../../target/playwright-results',
  use: {
    baseURL: process.env.APP_URL ?? 'http://localhost:8080',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
});
