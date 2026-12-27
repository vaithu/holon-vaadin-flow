# Implementation Plan (Phase 2 onward) — awaiting approval

Phase 1 is complete: feasibility is demonstrated (see poc-results.md). Phases follow spec §16. Each phase ends with
a build, automated tests, real test output and updated docs.

## Phase 2 — Docker foundation (implemented; first start on a Docker host pending)
- [x] `docker/compose.yaml` rewritten:
  - profiles (default / `sample` / `load` / `host-metrics`)
  - pinned images
  - health checks, restart policies and resource limits
  - two isolated networks
  - Docker secrets
  - loopback-only ports
- [x] **Platform PostgreSQL** (separate from the app DB) with a Flyway schema (`platform-db/`) covering every spec
  §7 entity. Credentials are stored as references only; scenario versions are immutable. Tested against real
  PostgreSQL 18.7.
- [x] App DB monitoring through a dedicated read-only role (`pg_monitor`) with `pg_stat_statements`.
- [x] Load generator health:
  - cAdvisor and node-exporter
  - recording rules per compose service
  - saturation and dropped-iteration alerts (with promtool unit tests)
  - infrastructure dashboard
- [x] `validate-docker.ps1`: static validation without a Docker daemon.
- [ ] Run the first-start checklist (docker-deployment.md) on a Docker host, including a 50-VU dashboard run.

## Phase 3 — Control plane (implemented; see control-plane.md)
- [x] Module `control-plane/` (Spring Boot 4.1 REST `/api/v1` plus a Vaadin Flow admin UI) and migration
  `V3__control_plane.sql`.
- [x] Application registration; environments with credentials stored by reference only, tenants, and
  production and destructive-run guards.
- [x] Scenario catalogue with immutable, validated versions; workload profiles (built-in smoke, load, stress,
  spike and soak, plus custom profiles).
- [x] Run management:
  - configuration snapshot
  - worker registration, heartbeat and stale detection
  - VU allocation across workers
  - lifecycle (start, abort, complete)
- [x] Result persistence: k6 summary import, metrics, before/after evidence.
- [x] Security: HTTP Basic for the API and form login for the UI, with separate admin and worker roles.
  Passwords come from secrets and are kept only as BCrypt hashes.
- [x] Tests: 20 unit, 5 API (real HTTP and PostgreSQL), and 1 Playwright UI test. Compose service
  `control-plane` is statically validated.
- [ ] Start the `control-plane` service on a Docker host (part of the first-start checklist).

## Phase 4 — Load engine
- [x] Converter hardening:
  - runtime node resolution (risk 1);
  - key lookup by column value, `keyWhere` (risk 2);
  - HAR scrubbing on import;
  - heartbeat during long think times;
  - Vaadin 25 fixture.
- [x] ~~Vaadin 24 LTS fixture~~: dropped; Vaadin 25 is the minimum (decided 2026-11-29).
- [ ] Verify the `vaadin-official` adapter with a trial key and produce a side-by-side comparison. Blocked: no
  trial key yet.
- [x] Recording import in the control plane: scrub, convert and store artifacts in a new scenario version.
  Workers download artifacts with SHA-256 verification.
- [x] k6 execution service, module `k6-worker` ([k6-worker.md](k6-worker.md)):
  - workload profiles scaled and weighted per scenario;
  - k6 execution segments per worker, so data stays unique across workers;
  - a secrets-only process environment for k6;
  - abort handling;
  - summary import per worker;
  - evidence captured after all workers finish;
  - automatic run completion.
- [x] Docker service `k6-worker` (profile `workers`, scalable). Statically validated only.
- [x] Verified end to end without Docker (`scripts\e2e-local.ps1`): 2 workers × 5 VUs, 100/100 business outcomes,
  0 failed requests, and 100 audited saves in the server evidence.
- [ ] Not yet verified: a real multi-scenario run, and a scenario with fewer VUs than workers. Prometheus
  ingestion of k6 metrics is configured (`WORKER_K6_OUT`) but not run.

## Phase 5 — Browser engine
Playwright workers running the same JUnit scenarios as real-browser users alongside protocol VUs; collect
navigation timing, Vaadin client round-trip and console errors.

- [x] Browser scenario API in `playwright-support`:
  - `BrowserScenario` and `BrowserSession`, with steps, data rows, secrets and `waitForVaadin`;
  - `PageProbe` collects navigation timing, paint, Vaadin round trips, heap and errors.

  The sample journey `samples/crm-scenarios` drives both the HAR recording IT and the browser load.
- [x] Shared `worker-core` module extracted from the k6 worker.
- [x] Control plane:
  - per-run `browserUsers` (0–1,000), sized independently of the k6 VUs;
  - Playwright scenario validation (jar plus `className`);
  - metric definitions in migration V5.
- [x] Module `browser-worker` ([browser-worker.md](browser-worker.md)):
  - one browser per user thread, with a fresh context per iteration;
  - data rows that do not overlap across workers;
  - per-step and page metrics, thresholds and redacted error samples.
- [x] Docker service `browser-worker` (profile `workers`, Playwright Java 1.63.0 image). Statically validated only.
- [x] Verified end to end without Docker (`scripts\e2e-local.ps1`, Edge):
  - browser-only, 3 users: passed, 8 iterations, workflow OK 1.0;
  - mixed, 10 k6 VUs on 2 workers plus 3 browser users: passed.
- [ ] Not yet verified:
  - the Docker image;
  - several browser workers in one run;
  - more than a few browser users per host.

## Phase 6 — Application instrumentation library ✅
Delivered as `loadtest-spring-boot-starter` ([instrumentation.md](instrumentation.md)); the sample app now uses it.
- [x] Vaadin: request timer by type (`VaadinRequestInterceptor`), session/UI gauges and counters, session lifetime.
- [x] JDBC statement timer by operation (wraps every `DataSource`; Hikari metrics unaffected).
- [x] Service-method timers, opt-in by package and stereotype annotation.
- [x] Database monitoring SPI with PostgreSQL provider: connections, locks, transactions, rows, cache hit
  ratio, top statements from `pg_stat_statements`.
- [x] Per-session memory estimates: sampled serialized size and post-GC heap delta per session.
- [x] Optional component-instance samples per UI, plus heartbeat counts in run evidence and reports.
- [x] Sample-app lifecycle integration test: heartbeats keep an idle UI alive, while
  `close-idle-sessions` enforces the configured HTTP session timeout.
- [x] Pluggable evidence endpoint (`EvidenceContributor`); the CRM audit moved to a `crm` contributor.
- [x] OpenTelemetry tracing in the sample app (OTLP to the collector under compose, off locally).
- [x] Grafana instrumentation row; alerts for DB connection saturation, lock waits, pool exhaustion.
- [x] 30 starter tests (embedded PostgreSQL, Vaadin fakes, auto-configuration); local e2e verified.
- Open: no trace store in the fixed stack (collector `debug` exporter); overhead not benchmarked separately.

## Phase 7 — Distributed execution ✅
Workers run on separate hosts and start together; results merge into one run-level view
([control-plane.md](control-plane.md), [k6-worker.md](k6-worker.md), [docker-deployment.md](docker-deployment.md)).
- [x] Coordinated start: workers report `ready`; the control plane sets `startAt` once all are ready. Failure
  before the start or a ready timeout (180 s) ends the run in `error`.
- [x] Run-level results: workers upload HdrHistogram partials (`POST /runs/{id}/results/partials`, migration V6),
  merged into scope `run`. Count, avg, min and max are exact; quantiles are accurate to about 0.1%.
- [x] k6 samples read in-process from `--out json=-` (with `--quiet`); browser metrics feed the same accumulator.
- [x] Generator capacity in `health.capacity`: CPU p90 or memory above threshold marks the worker saturated, and
  the run's status reason gets a warning. `recommendedMaxVus` is reported.
- [x] Data partitioning across workers (k6 execution segments, `idInTest` / `iterationInTest`; Phase 4).
- [x] `docker/compose.workers.yaml` for dedicated generator hosts (+ node-exporter), checked by `validate-docker.ps1`.
- [x] Local e2e with 3 k6 workers split 5/10/15 VUs: all started at `startAt` with 0 ms late. The merged
  `http_reqs` count of 7,050 equals the per-worker sum, and the merged p95 is 139.25 ms (workers: 137.4–140.6 ms).
  All workers were flagged saturated, which is correct on a shared laptop.
- Deviation: dropped iterations are a warning, not a saturation verdict (a slow system under test causes them too).
- Open:
  - per-worker credentials;
  - Docker multi-host run not executed (no Docker host available);
  - several browser workers in one run not yet exercised end to end.
## Phase 8 — Reporting and intelligence ✅
Per-run JSON and HTML reports, comparison with a baseline run, and evidence-based bottleneck findings
([reporting.md](reporting.md)).
- [x] **Report.** Report JSON (`formatVersion` 1) and a self-contained HTML report with no scripts and a CSP.
  Sections:
  - run, configuration and load shape (protocol vs browser users, scenario and tenant shares);
  - throughput and errors;
  - latency per metric and step;
  - workers and generator capacity;
  - JVM, Vaadin (including heartbeat requests), session memory and PostgreSQL over the run interval.
- [x] **Downloads.** Raw export (JSON) and metrics CSV with formula escaping, through both the REST API and the
  admin UI Report tab.
- [x] **Storage.** Finished runs' default reports are stored (migration V7, SHA-256) and invalidated when new
  results arrive.
- [x] **Bottleneck analysis.** 24 rules covering:
  - the load generator;
  - errors and business outcome;
  - Vaadin UIDL, retained sessions and session-memory projection to the target user count;
  - GC and heap;
  - DB connections, deadlocks, lock waits, temp spill, cache hit, rollbacks, slow and dominant SQL;
  - browser LCP and errors.

  Each rule fires only on measured values. Areas that could not be checked are listed as "not assessed".
- [x] **Comparison.** Automatic baseline: the newest earlier passed run with the same environment and scenarios.
  - A 10% tolerance applies; ratio metrics use an absolute tolerance and latency has a 1 ms noise floor.
  - A different load shape is reported as not comparable.
- [x] **Local e2e** (`-Runs 2`, 30 VUs over 3 workers). Both runs passed:
  - Run #2 was compared automatically with run #1: 0 regressions and 9 improvements (p95 291 → 174 ms), which is
    consistent with JVM warm-up.
  - Findings on both runs: saturated generators; retained sessions (235, then 504, against 30 VUs, because the
    journeys do not log out); and a projection of 624 MiB–1.1 GiB of heap for 10,000 users.
- Open:
  - HikariCP pool, servlet threads, CPU and I/O are in Prometheus/Grafana but not in run reports, so they are
    "not assessed";
  - thresholds are global constants.

## Phase 9 — Validation
Status: **closed** (2026-11-29). Tooling complete and local stages run; the 10,000-user target is **not verified**
and stays open as the hardware-pending item below.

Progressive runs at 100 / 500 / 1,000 / 2,500 / 5,000 / 10,000 users on dedicated hardware with the per-stage
checks of spec §15. Inventory and invoice sample workflows. Final capacity report. Details and results:
[validation.md](validation.md).

- [x] **Tenants.** `tenantDistribution` splits each journey across tenants (k6 scenarios per tenant, rotating
  tie-break). Reports have `tenantResults` and tenant comparison rows.
- [x] **Sample workflows.** Four tenants; inventory adjust and invoice create journeys next to customer edit.
  The `crm` evidence carries per-tenant counts and three data invariants. Rule `invariant-violations` (critical).
- [x] **Capacity report.** `GET /api/v1/capacity-report[.html]`: ten §15 checks per stage, highest contiguous
  passing stage, workloads, negative control, caveats. Nothing is extrapolated.
- [x] **Profile templates** (`profiles/`): load 10,000, stress 15,000, spike 10,000, soak 5,000 for 8 h, noisy
  neighbour 10,000.
- [x] **Orchestration.** `validate-capacity.ps1` (progressive, stress, spike, endurance, noisy neighbour, negative
  control) on top of `e2e-local.ps1 -Plan`.
- [x] **Local runs** (one 8-core workstation, shared host). All 8 runs had 0 errors, 100% business outcome and
  invariants 0; the negative control was detected. No stage was verified because the generators were saturated
  on every run (stage 100 failed only `generator-health`; stage 500 also `response-time`: client 457 ms vs
  server 28.7 ms per UIDL request).
- [ ] **Pending on dedicated hardware:** stages 1,000–10,000, re-runs of 100 and 500 with unsaturated
  generators, the full-size stress/spike/soak templates, a conclusive noisy-neighbour run, and browser users at
  scale.

## Open decisions for approval
1. Docker host for Phase 2 (this workstation cannot install Docker due to policy).

Decided:
- the control plane has a REST API plus a basic Vaadin Flow admin UI (Phase 3);
- minimum versions are **Vaadin 25 and Java 25** (2026-11-29). This replaces the spec's Java 21 baseline; older
  Vaadin versions (24 LTS) are not supported.
