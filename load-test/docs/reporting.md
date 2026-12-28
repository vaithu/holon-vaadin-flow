# Reporting and Intelligence (Phase 8)

Every run gets a report built only from what was stored for it: merged metrics, worker health (including
generator capacity), the configuration snapshot and the `before`/`after` evidence. Nothing is estimated where a
value was not measured. Missing values are left out and listed under **Not assessed**, so a short report is
never mistaken for a clean one.

## Formats and access

| Output | REST (`/api/v1`, ADMIN) | Admin UI (Run detail → Report) |
|---|---|---|
| Report JSON (`formatVersion` 1) | `GET /runs/{id}/report?baseline=&targetUsers=` | "Report JSON" download |
| Self-contained HTML | `GET /runs/{id}/report.html?baseline=&targetUsers=&download=true` | "Open HTML report" (new tab) |
| Regenerate the stored report | `POST /runs/{id}/report` | "Regenerate" |
| Raw export (snapshot, workers, metrics, definitions, partials, evidence) | `GET /runs/{id}/export` | "Raw export" |
| Metrics CSV (`metric_key,scope,stat,value,unit`) | `GET /runs/{id}/metrics.csv` | "Metrics CSV" |

- `baseline`: empty selects the baseline automatically, `none` disables the comparison, or pass a run id. A run
  id must be another finished run.
- `targetUsers` overrides the user count used by the session-memory projection. The default comes from
  `loadtest.reports.target-users` (10000).
- **Storage.** The default report (automatic baseline, default target) of a *finished* run is stored as JSON and
  HTML in table `report` (migration V7) with its SHA-256 and size. The comparison is stored in `run_comparison`.
- **Invalidation.** New metrics, partials, k6 summaries or evidence for a run delete the reports stored for it,
  and any reports that use it as a baseline. Reports of unfinished runs are never stored and are marked
  `provisional`.
- **Downloads.** The UI serves downloads through session-bound Vaadin download handlers, because the REST API uses
  a separate stateless Basic-auth chain.

### HTML safety

The HTML has no scripts and no external resources. It is a single file with inline CSS and an inline SVG
percentile chart. It carries `Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; img-src data:`,
both as a meta tag and, when served, as a header, together with `X-Content-Type-Options: nosniff`. All stored text
is HTML-escaped: labels, scenario and worker names, and SQL text. CSV fields are quoted, and leading `= + - @ TAB CR`
are prefixed with `'` to defuse spreadsheet formulas.

## Report contents (spec §11)

| Section | Source |
|---|---|
| Run, application, environment | run row and configuration snapshot |
| Load: peak, protocol vs browser users, duration, profile definition (ramp-up, think time, thresholds), scenario and tenant shares | snapshot |
| Throughput, errors, business outcome | merged `run` metrics (`http_reqs`, `iterations`, `http_req_failed`, `checks`, `business_outcome_ok`, `vaadin_*`, `browser_*`) |
| Latency percentiles (avg, med, p90, p95, p99, max) per trend metric and per journey step | `run` and `run/step:` scopes |
| Workers: VUs, status, capacity (CPU p90, memory, saturated, recommended max VUs), per-worker p95 | run workers and `worker:` scopes |
| Server: JVM (heap, GC time over the run, threads), Vaadin (sessions, UIs, requests including heartbeats), session memory and optional sampled UI component counts, PostgreSQL (connections, TPS, cache hit, deadlocks, temp bytes, rollbacks, top statements by run-interval time) | evidence `after` minus `before`; a negative difference is treated as a counter reset |
| Application-specific evidence (e.g. `crm`) | other evidence sections, shown as-is |
| Findings, recommendations, not assessed | `BottleneckAnalyzer` |
| Comparison | `RunComparison` against the baseline |

## Bottleneck analysis (spec §12)

Each rule fires only on measured values above a stated threshold. Each finding carries its evidence values, its
threshold and a recommendation. The thresholds are constants in `BottleneckAnalyzer`.

| Rule | Severity | Fires when |
|---|---|---|
| `generator-saturated` | warning | a worker's capacity sample says saturated (CPU p90 or memory over threshold) |
| `dropped-iterations` | warning | k6 `dropped_iterations` > 0 |
| `uneven-distribution` | warning | per-worker p95 differ by > 1.5× and > 50 ms |
| `http-errors` | warning / critical | `http_req_failed` > 0.1% / > 1% |
| `check-failures` | warning | `checks` < 99% |
| `business-outcome`, `browser-workflow` | warning / critical | outcome rate < 100% / < 99% |
| `vaadin-protocol-errors` | critical | UIDL protocol failures or application errors |
| `slow-uidl` | warning | UIDL p95 > 1000 ms |
| `gc-overhead` | warning / critical | GC time > 5% / > 10% of the measured interval |
| `heap-pressure` | warning | post-GC heap > 70% of max heap |
| `session-memory-projection` | info / warning | always shown when measured; warning if `idle heap + per-session heap × target users` > 70% of max heap |
| `ui-state-large` | warning | mean serialized session > 256 KiB |
| `retained-sessions` | warning | active sessions after the run > 2× peak VUs |
| `db-connections` | warning | connections > 80% of `max_connections` |
| `deadlocks` | critical | deadlocks increased during the run |
| `invariant-violations` | critical | any evidence section's `invariants` entry is > 0 after the run (application-defined consistency checks, see [instrumentation.md](instrumentation.md#data-invariants)) |
| `lock-waits` | warning | lock waiters at the `after` snapshot |
| `temp-spill` | warning | temporary file bytes increased |
| `cache-hit` | warning | buffer cache hit < 99% over > 1000 blocks |
| `rollbacks` | warning | rollbacks > 1% of transactions |
| `slow-sql` | warning | statement mean > 50 ms over ≥ 10 calls in the run interval |
| `dominant-sql` | info | one statement > 40% of tracked DB time with ≥ 100 calls, and not slow |
| `browser-lcp` | warning | LCP p95 > 2500 ms |
| `browser-errors` | warning | page or console errors > 0 |

**Not assessed by design.** These signals exist as Prometheus/Grafana time series but are not stored with a run:
connection-pool (HikariCP) wait and exhaustion, servlet threads, host CPU, network and disk. The report says so
every time. CPU-vs-DB-vs-pool attribution therefore relies on the run-interval evidence above, not on time series.

## Comparison (spec §14)

- **Automatic baseline.** The newest earlier `passed` run in the same environment with the same scenario set
  (key, version and weight), preferring the same workload profile.
- **Rows.** HTTP avg/med/p95/p99, UIDL p95/p99, request and iteration rates, error/check/outcome rates, and the
  derived GC overhead, heap per session, serialized session size and DB milliseconds per request.
- **Verdicts.**
  - A row is `worse` (a regression) only beyond the tolerance: `loadtest.reports.regression-tolerance`, default
    10% relative.
  - Ratio metrics use 0.5 percentage points absolute instead.
  - Latency changes under 1 ms are noise.
- **Load shape.** Different environment, executor, peak VUs, duration, browser users or scenarios mark the
  comparison `comparable: false` and list the differences.

## Verification

- **Unit tests.**
  - `ReportEngineTest` (8): no findings without data; healthy data gives no warnings; every rule fires above its
    threshold; counter reset; saturation; comparison tolerance and direction; load-shape mismatch; JSON omits
    unmeasured values; HTML escaping and CSP.
  - `ReportServiceCsvTest`: CSV quoting and formula prefix.
- **API test.** `ControlPlaneApiTest` checks:
  - the worker role gets 403;
  - the report matches the imported p95 (86.27 ms);
  - two reports are stored and invalidated by new evidence, then regenerated;
  - the HTML content type and CSP header;
  - invalid baselines give 400;
  - `targetUsers` is honoured;
  - export and CSV row counts.
- **Local e2e** (`e2e-local.ps1 -Vus 30 -Duration 1m -WorkerMaxVus 5,10,15 -Runs 2`, sample CRM): both runs
  `passed`.
  - **Run #1.** 5,875 requests, p95 291 ms. No baseline.
  - **Run #2.** 6,725 requests, p95 173.75 ms. Compared automatically with run #1: comparable, 0 regressions,
    9 improvements (for example p95 291 → 174 ms, heap per session 114.2 → 61.3 KiB). The improvement is
    consistent with JVM warm-up on the second run, not with an application change.
  - **Findings on both runs.**
    - `generator-saturated`: all three workers on one laptop.
    - `retained-sessions`: 235 and then 504 sessions still active after 30 VUs, because the journeys do not log
      out.
    - `session-memory-projection` (info): 10,000 users would need about 1.1 GiB on run #1 and 624 MiB on run #2,
      out of a 2 GiB heap.
  - No slow-SQL finding fired: the costliest statement averaged 28–33 ms, under the 50 ms threshold.

## Limits

- The thresholds are fixed constants and are not configurable per application.
- The per-session heap estimate is the sampling estimate from the instrumentation library (see
  [instrumentation.md](instrumentation.md)). It is not a heap dump.
- Reports describe one run's interval. Time-series correlation, such as a pool exhausted at minute 7, needs
  Grafana.
