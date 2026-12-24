# Architecture — Phase 1 Proof of Concept

## Goal

Prove that a Vaadin Flow user journey can be recorded once with a real browser, converted automatically into a
protocol-level k6 script, and replayed by many independent virtual users that drive **real** server-side
Vaadin state, business logic and PostgreSQL transactions — using only open-source components.

## Component view

```mermaid
flowchart LR
  subgraph Authoring
    PW[Playwright JUnit scenario<br/>CustomerEditScenarioIT] -->|LoadTestRecording| HAR[(HAR file)]
    HAR --> CLI[har-converter CLI]
    CLI -->|SPI: HarToK6Converter| OV[open-vaadin converter]
    CLI -.optional, licensed.-> OF[vaadin-official adapter]
    OV --> JS[k6 script + vaadin-k6.js runtime + CSV data]
  end
  subgraph Execution
    JS --> K6[k6 protocol VUs]
    K6 -->|HTTP: init / UIDL / login| APP[Sample CRM<br/>Vaadin 25.3 + Spring Boot 4.1]
    APP -->|JDBC / Hikari| PG[(PostgreSQL 18)]
  end
  subgraph Evidence
    APP --> ACT[Actuator :8082<br/>prometheus + loadtestevidence]
    PG --> ACT
    ACT --> PROM[Prometheus] --> GRAF[Grafana]
    K6 -.remote write.-> PROM
  end
```

## Modules

| Module | Responsibility | Key types |
|---|---|---|
| `playwright-support` | Starts a browser context with full HAR recording (`HarMode.FULL`, `HarContentPolicy.EMBED`) configured from system properties. Application-neutral. | `LoadTestRecording` |
| `har-converter` | Converts HAR to k6. Stable SPI so converters can be swapped. | `HarToK6Converter`, `ConversionRequest`, `ConversionOptions`, `ConversionResult`, `Converters` (ServiceLoader), `ConverterCli` |
| `har-converter` / `open-vaadin` | Our converter: Vaadin protocol aware, emits readable JS calling a small runtime library. | `VaadinHarConverter`, `HarReader`, `vaadin-k6.js` |
| `har-converter` / `vaadin-official` | Adapter that shells out to Vaadin's `testbench-converter-plugin` when a licence is available. | `OfficialVaadinPluginConverter` |
| `samples/crm-app` | System under test with four tenants (users bound to one tenant, every query tenant-scoped). Three journeys: customer edit (lazy Grid, search, status filter, optimistic locking, audit), inventory stock adjustment and invoice creation (stock movements). | `CustomersView`, `InventoryView`, `InvoicesView`, `CustomerService`, `InventoryService`, `InvoiceService` |
| `samples/crm-app` metrics | Proof that load is real: business timers, per-tenant counts and data invariants (stock, invoice totals, cross-tenant references) in the `crm` evidence section. | `CrmEvidenceContributor` |
| `loadtest-spring-boot-starter` | Reusable instrumentation for any app under test: Vaadin/JDBC/service/DB meters, session-memory estimates, `loadtestevidence` endpoint ([instrumentation.md](instrumentation.md)). | `LoadTestInstrumentationAutoConfiguration`, `EvidenceContributor`, `DatabaseMonitorProvider` |

## Conversion pipeline (open-vaadin)

1. **Read** HAR entries (base64 bodies decoded).
2. **Filter**: only same-origin requests; static resources (`/VAADIN/build|static|themes`, images, fonts,
   `.js`/`.css`, …) skipped unless `--include-static` (browsers cache them; they do not exercise application logic).
3. **Classify** each request: `v-r=init` → `s.init`, `v-r=uidl` → `s.uidl`, `v-r=heartbeat` → `s.heartbeat`,
   HTML GET → `s.document`, form POST → `s.formPost`, other GET → `s.get`.
4. **Correlate** dynamic values at run time instead of replaying recorded ones:
   - `Vaadin-Security-Key` (UIDL `csrfToken`), `syncId`, `clientId`, `v-uiId` — tracked by `VaadinSession`.
   - Spring Security `_csrf` — taken from `<meta name="_csrf">` of the last HTML document.
   - Grid item keys — learned from `$connector.set(index, items)` responses, referenced as `s.key(node, position)`.
5. **Parameterise**: recorded literals mapped to data columns (`--param "Customer 00042=search"`), user name from
   a users CSV per VU, password from an environment variable (never written to the script).
6. **Assert**: every UIDL response checked for HTTP 200, valid JSON, no `appError`/unexpected `sessionExpired`;
   responses that contained a business confirmation in the recording (`--expect-text "Customer saved"`) must contain
   it again (`business_outcome_ok` metric). Logout requests are detected (`endsSession`) and tolerated.
7. **Pace**: think time (`ACTION_THINK_MS`, `PAGE_THINK_MS`, ±`THINK_JITTER`) inserted before user actions only.
8. **Emit**: `scenario.js` with executor choice (`per-vu-iterations` or `ramping-vus` via env) and thresholds.

k6 resets the cookie jar per iteration, so each iteration is a new browser-like session: anonymous visit → login →
work → logout. This models journeys, not held users: for "N users connected at once" use one UI per VU with
`noCookiesReset` (see [lessons-learnt.md](lessons-learnt.md)).

## Design decisions

| Decision | Rationale |
|---|---|
| Own converter behind an SPI; official plugin optional | Vaadin's converter and load-test support are under the commercial Vaadin licence with a runtime licence check (see licensing assessment). The SPI keeps the official plugin usable for licensed users. |
| Generated script calls a runtime library (`vaadin-k6.js`) | Keeps scripts short and reviewable; protocol fixes land in one place. |
| Item keys correlated by *node + position*, not by value | Keys are server-generated per session; position in the rendered page is what a user acts on. |
| Business assertions via recorded confirmation text | Vaadin silently ignores RPC to unknown nodes, so HTTP 200 alone does not prove work happened. |
| Separate evidence endpoint + DB audit table | Lets every run be checked against server and database facts independent of k6. |
| Outside the root Maven reactor | Keeps the platform independent of the application(s) under test, as required by the spec. |
| Minimum Java 25 (`release 25`) and Vaadin 25 | User decision (2026-11-29), replacing the spec's Java 21 baseline. Built and run on JDK 25.0.4. Images use Temurin 25 JRE; the browser worker copies it into the Playwright image, which ships Java 21. |

## Separation of user types (spec §15)

| Concept | Where measured in the PoC |
|---|---|
| Protocol virtual users | k6 `vus`, `iterations` |
| Authenticated Vaadin sessions | `vaadin_logins` (k6), `vaadin.sessions.*` meters (server), distinct `session_hash` in audit table |
| Real browser users | Only the recording run (1 Edge browser). Browser load was added in Phase 5 ([browser-worker.md](browser-worker.md)). |
| Database transactions | `pg_stat_database.xact_commit` delta; `customer_audit` rows |

## Distributed execution (Phase 7)

```mermaid
sequenceDiagram
  participant CP as Control plane
  participant W1 as Worker 1..n (k6 / browser)
  CP->>W1: assignment (VUs, execution segment)
  W1->>W1: download artifacts, plan, resolve secrets
  W1->>CP: status ready
  Note over CP: last worker ready: startAt = now + start delay
  W1->>CP: poll every 500 ms, receives startsInMillis
  W1->>W1: sleep, then start load at startAt
  W1->>CP: k6 summary (scope worker:name), partial (HdrHistogram per trend)
  CP->>CP: merge all partials into scope run
  W1->>CP: finished + health.capacity
  Note over CP: all workers terminal: passed / failed / error (+ saturation warning)
```

- **Start barrier:** `startsInMillis` is relative to the control plane's clock, so host clocks need not agree.
  If a worker fails before the start, or the workers are not all ready within the timeout, the run ends in `error`.
- **Mergeable results:** workers stream engine samples (k6 `--out json=-`, browser metrics) into
  `MetricAccumulator` (worker-core). The control plane's `PartialMerger` combines the workers' accumulators:
  - counts and sums are added and min/max taken, so count, avg, min and max are exact;
  - HdrHistograms are added, so percentiles are accurate to 3 significant digits.
- **Generator capacity:** `CapacityMonitor` flags workers whose CPU p90 or memory exceeds its threshold. The run
  stays valid, but its status reason warns that the results may understate the application.
- **Deployment:** `docker/compose.workers.yaml` runs workers on dedicated generator hosts
  ([docker-deployment.md](docker-deployment.md)).

## Reporting (Phase 8)

Reports are pure functions of stored run data, in package `controlplane.report`:

1. `ReportService` loads a `ReportData` snapshot: run, configuration, workers, metrics, before/after evidence and
   metric definitions. It also picks the baseline.
2. `BottleneckAnalyzer` turns measured values into findings with evidence, threshold and recommendation.
3. `RunComparison` compares the run with its baseline using a tolerance.
4. `ReportBuilder` produces the JSON; `HtmlReportRenderer` renders it as script-free HTML.

The default reports of finished runs are stored and invalidated by new results. Details are in
[reporting.md](reporting.md).

## Validation (Phase 9)

- **Tenants.** A profile's `tenantDistribution` splits each journey across tenants (k6 scenarios
  `<journey>--<tenant>`); reports add `tenantResults` per tenant.
- **Capacity report.** `CapacityReport` places runs on the stages 100 … 10,000 by concurrent users, applies the ten
  spec §15 checks to each stage's newest run and verifies a stage only if it and every lower stage passed. Stress,
  spike and soak runs are listed as workloads; stages without a run are "not run", never extrapolated. A
  negative-control run must fail visibly.
- **Profiles and scripts.** `profiles/` holds the 10,000-user templates; `scripts/validate-capacity.ps1` generates
  a run plan and executes it with `e2e-local.ps1 -Plan`. Details and the measured results are in
  [validation.md](validation.md).
