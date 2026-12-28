# Playwright browser install — known failure and workaround

## Symptom

`npx playwright install chromium` fails almost immediately with:

```
Failed to install browsers
Error: Failed to download Chrome for Testing 153.0.8010.12 (playwright chromium v1243), caused by
Error: Download failure, code=1
```

and the e2e tests then fail with:

```
Error: browserType.launch: Executable doesn't exist at
  ...\ms-playwright\chromium_headless_shell-1243\chrome-headless-shell-win64\chrome-headless-shell.exe
```

## Diagnosis (do not re-litigate this)

It is **not** a network, proxy, TLS, firewall or disk-permission problem:

| Check | Result |
| --- | --- |
| `HTTP_PROXY` / `HTTPS_PROXY` / npm proxy / WinHTTP | all unset — direct access |
| `cdn.playwright.dev` reachability | reachable (returns an HTTP response) |
| `GET .../chrome-win64.zip` from PowerShell | **HTTP 200, 195.62 MB** |
| Measured throughput | **~8–11 MB/s** (full file in ~20 s) |
| Small artifacts (`ffmpeg-1011`, `winldd-1007`) | downloaded fine |

The tell: with `DEBUG=pw:install` and
`PLAYWRIGHT_DOWNLOAD_CONNECTION_TIMEOUT=300000`, Playwright still aborted
**~6 seconds** in while reporting `timed out after 300000ms`. The configured
timeout is not being honoured — Playwright's bundled Node downloader tears the
socket down early on this large transfer. Raising the timeout does not help,
and neither does retrying.

## Workaround

Bypass Playwright's downloader and populate the browser cache directly:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\pw-manual-install.ps1
```

`pw-manual-install.ps1` (repo root) downloads the Chrome-for-Testing zips over
plain `HttpWebRequest`, extracts them into `%LOCALAPPDATA%\ms-playwright\` with
the layout Playwright expects, and writes the `INSTALLATION_COMPLETE` marker
files that make Playwright treat them as installed. It is idempotent — it skips
any browser already present.

Verified afterwards: `chromium.launch()` succeeds, `version=153.0.8010.12`.

## Keeping it in sync

The script pins revision **1243** / Chrome for Testing **153.0.8010.12**, which
matches `playwright-core` **1.63.0**. If you bump the Playwright dependency,
re-read the new values from
`demo/node_modules/playwright-core/browsers.json` (the `chromium` /
`chromium-headless-shell` `revision`) and the version printed in the
`pw:install` log, then update `$targets` in the script.

## Running the tests

`playwright.config.ts` has no `webServer` block — it expects the demo app to
already be serving on `http://localhost:8080`:

```powershell
cd demo
mvn spring-boot:run      # in one terminal
npx playwright test      # in another
```

Override the target with `PLAYWRIGHT_BASE_URL` if needed.

