# Protocol Investigation — Vaadin Flow 25.3.1

Source: a real HAR recorded by Playwright (Edge) running `CustomerEditScenarioIT` against the sample CRM app
(Vaadin 25.3.1, Spring Boot 4.1.1, Spring Security form login, push disabled). 87 HTTP entries: 27 dynamic,
60 static. All statements below were observed in that recording or confirmed by replaying it with k6.

## 1. Session bootstrap

| # | Request | Observation |
|---|---|---|
| 1 | `GET /` | 302 → `/login` (Spring Security). Creates `JSESSIONID`. |
| 2 | `GET /login` | HTML page with `<meta name="_csrf" content="…">`, `_csrf_parameter`, `_csrf_header` (`X-CSRF-TOKEN`). |
| 3 | `GET /?v-r=init&location=login&…` | JSON. `appConfig.v-uiId` = UI id; `appConfig.uidl` = first UIDL payload with `Vaadin-Security-Key`, `Vaadin-Push-ID`, `syncId: 0`, `clientId: 0`. Query string carries browser details (screen size, timezone, `v-wn` window name) — replayed verbatim. |

## 2. UIDL request/response

- `POST /?v-r=uidl&v-uiId=<id>`, `Content-Type: application/json`.
- Body: `{"csrfToken": <Vaadin-Security-Key>, "rpc": [...], "syncId": <last server syncId>, "clientId": <last server clientId>}`.
- Response: plain JSON object (**no** `for(;;);` prefix in Vaadin 25), containing new `syncId`, `clientId`,
  `changes`, `execute`, optional `meta`.
- The client must echo the latest `syncId`/`clientId`; the runtime library (`VaadinSession.uidl`) tracks them.
- `meta.appError` → server-side error; `meta.sessionExpired: true` → session gone (expected after logout).

### RPC types observed

| Type | Example | Replay strategy |
|---|---|---|
| `event` | `{"type":"event","node":29,"event":"click","data":{…}}` | Verbatim (node id + event). |
| `mSync` | `{"type":"mSync","node":20,"feature":1,"property":"value","value":"Customer 00042"}` | Value parameterised from data CSV when mapped. |
| `publishedEventHandler` | `{"templateEventMethodName":"select","templateEventMethodArgs":["42"],"node":9,"promise":3}` | Grid item key replaced by `s.key(9, 0)`; promise ids are deterministic per UI and replayed. |
| `event` `item-click` | `event.detail.itemKey: "42"` | Replaced by `s.key(9, 0)`. |
| `event` `ui-navigate` | `{"route":"/","query":"continue",…}` | Verbatim. |

### Grid item keys

The server sends rows through `execute` entries of the form
`[{"@v-node": 9}, 0, [{"key": "42", "col0": …}, …], "return $0.$connector.set($1,$2)"]`.
The keys are per-session `KeyMapper` values; in this app they happen to equal database ids, but that is not
guaranteed. The converter records which `(node, position)` produced the key used later and generates
`s.key(node, position)`; `VaadinSession.collectKeys` rebuilds the map from each live response.
Only `$connector.set` executions are scanned — `changes` entries also use a `"key"` field (property names).

### State-tree node ids

Node ids (grid 9, status select 19, search field 20, logout 23, save 29, credit field 33, dialog 45, …) are
allocated deterministically for the same UI code path, so verbatim replay works as long as the component tree is
built identically. **Vaadin silently ignores RPC to a missing node** (HTTP 200, no error), which is why the PoC adds
business assertions (`--expect-text`) and server-side evidence.

## 3. Authentication

- `POST /login`, `application/x-www-form-urlencoded`: `_csrf`, `username`, `password`.
- Success: 302 → `/?continue` and a **new** `JSESSIONID` (session-fixation protection). Failure: 302 → `/login?error`.
- After login a fresh `GET /?continue` + `v-r=init` creates the authenticated UI (the UI id continues to increase).
- The recorded password appears only in this form POST (in `postData.text` and `postData.params`), never in UIDL.
  The converter replaces it with `__ENV.<passwordEnv>`; HAR files are treated as secrets.
- No `XSRF-TOKEN` cookie was issued, so the CSRF meta tag is the correlation source.

## 4. Logout

- Logout button click → UIDL response with `meta.sessionExpired: true` and an `execute` that redirects to `/`
  (in the browser recording the body was captured as empty, length 0).
- Followed by `GET /` → 302 `/login` → new anonymous session and UI.

## 5. Not exercised / not applicable here

| Topic | Status |
|---|---|
| Push (WebSocket / long polling) | Disabled in the sample. HAR cannot capture WebSocket frames; k6 would need its `k6/websockets` API. Open issue for push-enabled apps. |
| Heartbeat (`v-r=heartbeat`) | Supported by the runtime; none recorded (scenario shorter than heartbeat interval). |
| Uploads (`/VAADIN/dynamic/…`) and `StreamResource` downloads | Skipped with a warning. |
| Hilla / React endpoints | Out of scope (Flow only). |
| Static resources | Skipped by default: 60 of 87 entries. With HTTP caching, real users fetch them once. |

## 6. Replay verification

A 1-VU replay of the converted script passed all 68 checks, including `"19 uidl click: contains \"Customer saved\""`,
and the database audit table gained exactly one row for that session. See [poc-results.md](poc-results.md).
