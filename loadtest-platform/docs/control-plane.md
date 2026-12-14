# Control Plane (Phase 3, distributed execution in Phase 7)

Module `control-plane/` (Spring Boot 4.1, Vaadin 25.3, PostgreSQL schema `platform`, migration
`V3__control_plane.sql`). It registers applications under test, keeps the scenario catalogue and workload
profiles, creates and coordinates runs, allocates workers and stores results. It does **not** execute load
itself; k6 and Playwright workers (Phases 4, 5 and 7) call its API.

## Running

```powershell
cd loadtest-platform
$env:MAVEN_OPTS='--sun-misc-unsafe-memory-access=allow'
cmd /c "mvn -B -q -pl control-plane -am package -DskipTests"
$env:CONTROL_PLANE_ADMIN_PASSWORD='<12+ characters>'; $env:CONTROL_PLANE_WORKER_PASSWORD='<12+ characters>'
java -jar control-plane\target\control-plane-0.1.0-SNAPSHOT.jar --spring.profiles.active=embedded-pg
```

- **UI and API:** `:8090`. **Actuator** (`health`, `prometheus`): `127.0.0.1:8091`.
- **`embedded-pg` profile:** starts a throw-away PostgreSQL for local use.
- **Without that profile:** set `PLATFORM_DB_URL`, `PLATFORM_DB_USER` and `PLATFORM_DB_PASSWORD`.
- **Migrations:** the app runs Flyway itself unless `CONTROL_PLANE_MIGRATE=false`. The Compose deployment sets
  it to false because `platform-migrate` owns the schema there.
- **Docker:** service `control-plane` in `docker/compose.yaml`; see [docker-deployment.md](docker-deployment.md).

## Security

| Area | Mechanism |
|---|---|
| `/api/**` | Stateless HTTP Basic, no CSRF (no cookies) |
| Admin UI | Vaadin form login (`/login`), session cookie, Vaadin CSRF protection |
| Users | Two in-memory users: `admin` (role ADMIN) and `worker` (role WORKER). Passwords come from `CONTROL_PLANE_ADMIN_PASSWORD` / `CONTROL_PLANE_WORKER_PASSWORD` (env or configtree secret), must be at least 12 characters, and are kept only as BCrypt hashes. Startup fails if either is missing. |
| WORKER may | register, heartbeat, read assignments and metric definitions, update its run-worker state, post metrics and k6 summaries, put evidence, complete a run |
| ADMIN may | everything |
| Actuator | separate management port, bound to loopback by default; not behind login |
| `/error` | permitted, so API 401/403/500 reach clients as JSON instead of a redirect to the login page |

**Credentials are references, never values.** Environment credentials are stored as `secretRef` strings in the
form `docker-secret:<name>`, `env:<NAME>`, `file:<path>` or `vault:<path>`. Scenario definitions, profiles,
environment settings and evidence are scanned. Values under sensitive keys (`password`, `token`, `cookie`,
`authorization`, `secret`, `api-key`, `session-id`, …) are rejected with 400 unless they are such references.

## REST API (`/api/v1`)

All bodies are JSON. **Status codes:**
- Create returns 201; read and update return 200.
- `PUT /runs/{id}/workers/{workerId}` returns 204.
- A validation failure returns 400 with `{"errors":[...]}`; an unknown id or key returns 404.
- A state or rule conflict returns 409.

| Resource | Endpoints |
|---|---|
| Applications | `GET/POST /applications`, `GET/PUT/DELETE /applications/{app}` |
| Environments | `GET/POST /applications/{app}/environments`, `GET/PUT/DELETE …/environments/{env}` |
| Credentials | `GET …/environments/{env}/credentials`, `PUT/DELETE …/credentials/{purpose}` |
| Tenants | `GET …/environments/{env}/tenants`, `PUT/DELETE …/tenants/{tenant}` |
| Scenarios | `GET/POST /applications/{app}/scenarios`, `GET/PUT/DELETE …/scenarios/{key}` |
| Scenario versions | `GET/POST …/scenarios/{key}/versions` (JSON, or multipart `version` + `files`), `GET …/versions/{n}` (immutable), `GET …/versions/{n}/artifacts` |
| Recordings | `POST …/scenarios/{key}/recordings` (multipart `har`, optional `options` and data `files`): scrub, convert and store as a new version |
| Artifacts (workers) | `GET /scenario-versions/{versionId}/artifacts`, `GET /scenario-versions/{versionId}/artifacts/{name}` (header `X-Content-SHA256`) |
| Profiles | `GET/POST /profiles`, `GET/PUT/DELETE /profiles/{key}` (built-ins are read-only) |
| Runs | `GET /runs?applicationKey=&status=`, `POST /runs`, `GET /runs/{id}`, `POST /runs/{id}/start`, `POST /runs/{id}/abort`, `POST /runs/{id}/complete` |
| Run workers | `PUT /runs/{id}/workers/{workerId}` (status and health) |
| Results | `GET /metric-definitions`, `GET/POST /runs/{id}/metrics`, `POST /runs/{id}/results/k6-summary`, `POST /runs/{id}/results/partials?scope=worker:<name>`, `GET /runs/{id}/evidence`, `PUT /runs/{id}/evidence/{before or after}` |
| Reports ([reporting.md](reporting.md)) | `GET /runs/{id}/report?baseline=&targetUsers=`, `GET /runs/{id}/report.html`, `POST /runs/{id}/report` (regenerate), `GET /runs/{id}/export`, `GET /runs/{id}/metrics.csv` |
| Capacity report ([validation.md](validation.md#capacity-report)) | `GET /capacity-report?runs=&stages=&negativeControl=&sharedHost=`, `GET /capacity-report.html` |
| Workers | `GET /workers`, `POST /workers/register`, `GET/DELETE /workers/{id}`, `POST /workers/{id}/heartbeat`, `GET /workers/{id}/assignments` |

### Run lifecycle

`pending` → `running` → `passed` | `failed` | `error`. `abort` is allowed from `pending` or `running`.

- **`POST /runs`** snapshots the application, environment, credential references, tenants, profile and the
  selected scenario versions into the run. Later edits do not change a past run. The request is refused with 409
  in these cases:
  - a scenario has no version yet;
  - a scenario modifies data and the environment does not allow destructive runs;
  - the environment kind is `production` and `confirmProduction` is not true.

  Production environments can never allow destructive scenarios.
- **`start`** sizes each engine independently. k6 scenarios get the profile's peak VUs. Playwright scenarios get the
  run's `browserUsers`, which comes from the run request or the profile's `browserUsers` (0–1,000). A run with
  Playwright scenarios and 0 browser users is refused at creation. Within each engine, VUs are
  divided among the online, healthy workers in proportion to their `maxVus`, so no generator saturates first.
  Start returns 409 when there is no such worker or not enough capacity. Allocated workers become `busy`.
- **`complete` / `abort`** set the outcome and release the workers to `online`.
- **Assignments** (`GET /workers/{id}/assignments`) give each worker:
  - the run snapshot and its `assignedVus`;
  - `engineVus`, the total for its engine;
  - a k6 `executionSegment` proportional to its VUs, plus the shared `executionSegmentSequence`, `workerIndex`
    and `workerCount`;
  - `captureEvidence`, true for exactly one worker per run;
  - its own `status`;
  - `otherWorkersActive`, the number of other run workers not yet finished;
  - `startAt` and `startsInMillis` once the coordinated start is set (both null before).
- **Coordinated start (Phase 7).** Worker states are `assigned` → `ready` → `running` → `finished` | `failed`.
  1. Each worker prepares its share (artifacts, secrets, plan) and reports `ready`. It then polls its assignment
     every second.
  2. When the last worker of the run reports `ready`, the control plane sets `startAt` to now plus
     `loadtest.workers.start-delay-seconds` (default 5 s).
  3. Each worker waits `startsInMillis` and starts its load. `startsInMillis` is computed on the control plane's
     clock, so clock skew between hosts does not matter. The remaining skew is the poll interval plus network
     latency; workers report it as `health.startLateMillis`.

  The run ends in `error` in two cases:
  - a worker reports `failed` before the start (the others would wait forever);
  - not every worker is ready within `loadtest.workers.ready-timeout-seconds` (default 180 s). A partial start
    would apply less load than requested.
- **Automatic completion:** when every worker of a running run has reported a terminal state (`finished` or
  `failed`), the run ends:
  - `error` if any worker failed;
  - `failed` if any worker reported `thresholdsPassed: false`;
  - `passed` otherwise.

  If any worker reported `health.capacity.saturated: true`, the status reason gets
  `; WARNING load generator saturated on [...]`. The status is not changed.

  The k6 worker is described in [k6-worker.md](k6-worker.md).
- **Stale workers:** a background check marks workers `offline` after `loadtest.workers.heartbeat-timeout-seconds`
  (30 s) without a heartbeat. Their active assignments are marked `failed`. Workers with run history cannot be
  deleted.

### Formats

**Scenario definition** (`ScenarioDefinitionValidator`):

```json
{ "formatVersion": 1, "engine": "k6", "script": { "type": "vaadin-k6", "ref": "customer-edit.js" },
  "steps": [ { "name": "Authenticate" }, { "name": "Save customer", "thinkTimeMs": 1500 } ],
  "thinkTime": { "actionMs": 1500, "pageMs": 3000 },
  "data": { "users": { "source": "users.csv", "partition": "per-vu" } },
  "assertions": [ { "type": "business-outcome", "metric": "business_outcome_ok", "min": 0.99 } ] }
```

- `engine` is `k6` or `playwright`.
- For `playwright`:
  - `script.ref` must name an uploaded `.jar`;
  - `script.className` is required and must be the fully qualified name of a `BrowserScenario`;
  - `script.type`, if present, must be `playwright-java`.

  See [browser-worker.md](browser-worker.md).
- `partition` is `per-vu`, `per-tenant` or `shared`.

**Workload profile** (`WorkloadDefinitionValidator`):
- **Executors:** k6 `constant-vus`, `ramping-vus`, `constant-arrival-rate` or `ramping-arrival-rate`.
- **Durations:** k6 syntax (`30s`, `1h30m`).
- **Optional:** `thresholds`, `gracefulStop`, `maxSessionDuration`, `tenantDistribution` and `browserUsers`
  (default 0, at most 1,000).
- **Built-ins:** `smoke` (2 VUs, 1 min), `load-50`, `stress-1000`, `spike-500` and `soak-100`.

**Results:**
- **`results/k6-summary`** accepts k6's `--summary-export` JSON. It stores trend stats (`avg`, `min`, `med`,
  `max`, `pNN`), rates and counts for metrics that are defined in `metric_definition`. The response reports
  `stored` and `ignored`.
- **`metrics`** accepts `[{metricKey, scope, stat, value}]`. Unknown metrics or stats return 400. The browser
  worker posts its `browser_*` metrics this way; migration `V5__browser_metrics.sql` defines them.
- **`results/partials`** (Phase 7, migration `V6`) accepts one worker's mergeable results:
  `{durationSeconds, metrics: [{metricKey, scope, type, ...}]}`. `scope` is null or `step:<name>`.

  | `type` | Fields |
  |---|---|
  | `trend` | `count`, `sum`, `min`, `max`, `histogram` (base64, compressed HdrHistogram `DoubleHistogram`) |
  | `counter` | `sum` |
  | `rate` | `passes`, `total` |
  | `gauge` | `max`, `last` |

  The query `scope` must be `worker:<name>`; scope `run` is reserved and returns 400. Re-uploading replaces that
  worker's partial. After each upload, every partial of the run is merged again into scope `run` (and
  `run/step:<name>`). Only metrics defined in `metric_definition` are merged:
  - **Trends:** count, avg, min and max are exact. `med`, `p90`, `p95` and `p99` come from the merged histogram,
    with 3 significant digits (about 0.1%).
  - **Counters:** count is the sum; rate is the sum of each worker's count / duration.
  - **Rates:** total passes / total samples.
  - **Gauges:** value is the sum of the last values; max is the sum of the peaks. This is an upper bound, because
    peaks need not coincide.

  The response's `stored` is the number of `run` metrics written. Limits: 2,000 metrics and 1.5 M base64
  characters per histogram.

## Admin UI

The admin UI is a Vaadin Flow app. Sign-in uses the `admin` user.

| View | Content |
|---|---|
| Test runs | List, filters and a "New run" dialog |
| Run detail | Snapshot, workers, report (findings, comparison, downloads), metrics and evidence; Abort |
| Applications | Register and edit applications |
| Application detail | Environments, credentials (references only), tenants, scenarios and versions |
| Test profiles | Built-in profiles (read-only) and custom profiles |
| Workers | Status, last heartbeat and delete |

## Tests

| Test | Kind | What it covers |
|---|---|---|
| `DefinitionTest` (14), `K6SummaryImporterTest` (3), `RunServiceSplitTest` (3), `ExecutionSegmentsTest` (4) | unit | Validators, secret scanning, k6 summary import, VU allocation, execution segments |
| `PartialMergerTest` (4) | unit | Histogram merge of workers with different value ranges (quantiles within 0.2% of exact), counter/rate/gauge merge, step scopes, unknown metrics skipped, validation errors |
| `ReportEngineTest` (8), `ReportServiceCsvTest` (1) | unit | Bottleneck rules and thresholds, not-assessed list, comparison verdicts, HTML escaping and CSP, CSV formula escaping |
| `ControlPlaneApiTest` | real HTTP, embedded PostgreSQL | Security and role separation, built-in profiles, full run lifecycle with two k6 workers (50 VUs over two 30-VU workers), refusals, abort, stale worker, login page, recording upload and artifacts, segment assignments and automatic completion. Phase 7: start barrier (`startAt`/`startsInMillis`), partial upload and re-upload, bad partials, merged `run` metrics, saturation warning, failure before the start, ready timeout. Phase 8: report, HTML (CSP header), export, CSV, baseline validation, stored-report invalidation |
| `AdminUiIT` (1) | Playwright (Edge), opt-in | Login, register an application, profiles, create a run, open it, abort it, sign out |

```powershell
cmd /c "mvn -B -pl control-plane -am verify"                    # unit + API tests
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'
cmd /c "mvn -B -pl control-plane verify -DskipUiTests=false"    # + browser test (uses installed Edge)
```

## Implementation notes

- **Jackson 3** fails on missing primitive fields by default.
  `spring.jackson.deserialization.fail-on-null-for-primitives=false` restores the usual behaviour for optional
  `int`/`boolean` fields.
- **Vaadin production bundle:** the `build-frontend` goal runs at `process-classes`, so tests start in production
  mode without the dev server.

## Known limitations

1. **Shared worker credential.** One `worker` login is shared by all workers. It is not bound to a worker id, so
   any worker can update or complete any run, or upload a partial for any `worker:` scope. Per-worker tokens were
   not part of Phase 7 and remain open.
2. **`complete` is a worker operation.** A single worker can still finish a multi-worker run on behalf of all
   others. The workers themselves no longer call it: runs complete automatically from the worker reports.
6. **Workers are trusted with partials.** A histogram is decoded on the control plane; its header could ask for a
   large allocation. The size of the encoded histogram is limited, but the decoded size is not.
3. **Users are in memory.** There are exactly two fixed users and no user management or SSO. Rotating a password
   means restarting with a new secret.
4. **`vault:` references are not resolved.** Credentials are stored and passed to workers only as references.
   The k6 worker resolves `env:`, `file:` and `docker-secret:`. `vault:` is not supported yet.
5. **No TLS.** Bind to loopback or put a reverse proxy in front, as for the other services.
