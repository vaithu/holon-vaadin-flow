# Validation (Phase 9)

Phase 9 checks spec §15 and §16: progressive stages up to 10,000 concurrent users, the workload modes, tenants
and a negative control, ending in a capacity report. This document describes the tooling and the results measured
so far. **The 10,000-user target is not verified.** The stages above 500 users need dedicated hardware and have not
been run. Nothing in this document is extrapolated.

## What was added

| Part | Where | Purpose |
|---|---|---|
| Tenants in workloads | profile `tenantDistribution` (`{tenant: percent}`), `WorkloadScheduler` | Each journey is split across tenants as k6 scenarios `<journey>--<tenant>` with env `TENANT` and tag `tenant` ([k6-worker.md](k6-worker.md#how-a-run-executes)) |
| Tenant results | run report `tenantResults` | Per tenant: load share, iterations, request p95, UIDL p95, checks and business-outcome rates, from the `tenant:<t>` metric scopes; tenant rows in the comparison |
| Sample workflows | `samples/crm-app`, `samples/crm-scenarios` | Four tenants (`acme`, `globex`, `initech`, `umbrella`) and three journeys: customer edit, inventory adjust, invoice create |
| Data invariants | `invariants` object in any evidence section; rule `invariant-violations` | Application-defined consistency checks must stay 0 ([instrumentation.md](instrumentation.md#data-invariants)) |
| Capacity report | `GET /api/v1/capacity-report[.html]` | Stage verdicts, workload runs, negative control (below) |
| Profile templates | `profiles/*.json` | 10,000-user load, 15,000-user stress, spike, 8-hour soak at 5,000, noisy neighbour ([profiles/README.md](../profiles/README.md)) |
| Plan runner | `scripts/e2e-local.ps1 -Plan` | Runs several profiles in sequence on one control plane and one set of workers; writes `runs.json` and the capacity report |
| Orchestrator | `scripts/validate-capacity.ps1` | Builds the plan from `-Stages` and `-Modes` |

## Capacity report

`GET /api/v1/capacity-report?runs=<id,id,…>&stages=100,500,…&negativeControl=<id>&sharedHost=true` (ADMIN;
`.html` gives the script-free HTML version with the same CSP as run reports).

- **Stages.** Runs of kind smoke, load and custom are placed on the highest stage that their concurrent users
  (protocol plus browser) reach. The newest run on a stage decides; earlier runs are listed.
- **Verdict per stage.** `pass` when the run passed its thresholds and all ten checks pass; `fail` when any check
  fails; `incomplete` when a check could not be measured; `not_run` when there is no run.
- **Verified stage.** The highest stage for which that stage *and every lower stage* passed. A gap stops the chain.
- **Workloads.** Stress, spike and soak runs get the same checks but are not stages.
- **Negative control.** A run built to fail (wrong password). It passes when the run is marked failed *and* its
  metrics show the failure (checks, business outcome or logins).
- **Caveats** are always printed, including the shared-host caveat when `sharedHost=true`.

The ten checks (spec §15), each with its criterion and the evidence values used:

| # | Check | Passes when |
|---|---|---|
| 1 | `sessions` | server sessions created ≥ iterations, and server UIs created ≥ 99% of client UI inits |
| 2 | `authentication` | logins > 0 and ≥ 99% of protocol iterations |
| 3 | `vaadin-interactions` | UIDL requests > 0, UIDL ok rate ≥ 99%, application errors ≤ 1% |
| 4 | `server-processing` | the server handled ≥ 99% of the UIDL requests the clients sent |
| 5 | `business-logic` | service calls > 0 with ≤ 1% errors, business outcomes ≥ 99%, no `invariant-violations` finding |
| 6 | `database-operations` | transactions committed > 0, rows read > 0, rows written > 0 if a scenario modifies data |
| 7 | `transactions` | rollback ratio ≤ 1% and no deadlocks |
| 8 | `errors` | HTTP failure and check rates measured, failures ≤ 1%, checks ≥ 99% |
| 9 | `response-time` | client UIDL mean ≥ 0.9 × server mean, and not both > 3 × and > 200 ms above it |
| 10 | `generator-health` | every worker finished, none saturated, no dropped iterations |

Check 9 catches measurements that do not reflect the server. A client that is faster than the server means
broken timing. A client that is much slower means client-side queuing, usually a saturated generator.

## Running it

Prerequisites: the sample app is running (`scripts\start-sample-app.ps1`), the three journeys are recorded
(`record-scenario.ps1 -TestClass CustomerEditScenarioIT`, `InventoryAdjustScenarioIT`, `InvoiceCreateScenarioIT`) and
the modules are packaged (`mvn -pl control-plane,k6-worker,browser-worker,samples/crm-scenarios -am package`).

```powershell
.\scripts\validate-capacity.ps1 -Stages 100,500 -Modes progressive,negative-control -OutputDir target\validation-progressive
.\scripts\validate-capacity.ps1 -Stages 200 -Modes stress,spike,endurance,noisy-neighbour -EnduranceUsers 100 `
    -EnduranceDuration 10m -Hold 2m -OutputDir target\validation-modes
```

| Mode | Shape (top = highest `-Stages` value) |
|---|---|
| `progressive` | per stage: ramp at about 5 users/s (at least 30 s), hold `-Hold`, 30 s ramp-down |
| `stress` | steps of top/2 (1 m ramp, 2 m hold) up to `-StressFactor` × top |
| `spike` | 10% of top, surge to top in 30 s, hold 2 m, drop back, 3 m recovery |
| `endurance` | `-EnduranceUsers` for `-EnduranceDuration` (kind soak) |
| `noisy-neighbour` | balanced run with `-QuietUsers` per tenant, then a run where three tenants keep the same absolute users (10% each) and one tenant takes 70%; compares per-tenant p95 in `noisy-neighbour.json` |
| `negative-control` | 10 users for 50 s with a generated wrong password that exists only in the worker processes; the stored credential reference is switched for this run and restored afterwards |

All runs use think time 1,000 ms per action and 3,000 ms per page, the thresholds `http_req_failed rate<0.01` and
`checks rate>0.99`, and an equal split across the four tenants unless the mode says otherwise. Each invocation
empties its `-OutputDir`. It contains `report-N.json/.html` per run, `runs.json`, `capacity-report.json/.html`
and, for noisy neighbour, `noisy-neighbour.json`.

For dedicated hardware, use the templates in `profiles/` through the REST API or the admin UI. Run the stages
100 → 10,000 in order with generators on their own hosts (`docker/compose.workers.yaml`), then call the capacity
report with all run ids and `sharedHost=false`.

## Results on this workstation (2026-11-29)

**Setup.** One Windows workstation with 8 logical processors and about 32 GiB RAM ran everything: the sample app
(2 GiB heap, embedded PostgreSQL), the control plane (embedded PostgreSQL) and two k6 workers. Protocol users
only; the three journeys ran together with four tenants. The capacity samples measure host CPU, so every worker
was flagged saturated (CPU p90 = 100%, and 93% even in the 10-user negative control). **Every latency below includes
client-side queuing on the generators and is an upper bound of what the application needs.**

### Progressive stages and negative control

| Run | Users | Status | Requests | Iterations | HTTP p95 | Client UIDL avg / p95 | Server UIDL mean | DB TPS | Stage verdict |
|---|---:|---|---:|---:|---:|---:|---:|---:|---|
| Stage 100 | 100 | passed | 42,037 | 1,521 | 86 ms | 16 / 50 ms | 3.7 ms | 48 | fail (generator health only) |
| Stage 500 | 500 | passed | 92,912 | 3,355 | 1,902 ms | 457 / 1,524 ms | 28.7 ms | 87 | fail (response time, generator health) |
| Negative control | 10 | **failed** (as intended) | 798 | 133 | 125 ms | 3 / 10 ms | 1.0 ms | 0.5 | negative control **pass** |

- **Capacity report:** "No stage was verified. Target 10000 users is not verified; 4 stage(s) not run yet.
  Negative control: pass."
- **Stage 100.** Checks 1–9 passed: 1,521 logins for 1,521 iterations, 28,348 UIDL requests all handled by the
  server, 27,678 service calls with 0 errors, business outcome 100%, 0 rollbacks, 0 deadlocks, invariants 0. Only
  `generator-health` failed.
- **Stage 500.** The application checks passed again (3,356 logins, 62,711 UIDL requests, 61,164 service calls,
  0 errors, invariants 0). The clients measured 457 ms per UIDL request while the server spent 28.7 ms, so
  `response-time` failed: the generators were queuing. Request throughput only rose from 161 to 281 per second
  for 5× the users.
- **Negative control.** Checks 91.7%, no logins and no business outcomes; the run was marked failed. The report
  detected it.
- **Tenants.** Iterations per tenant were 379–381 at stage 100 and 835–841 at stage 500 (balanced). Tenant p95s
  were within 14% of each other at stage 100 (81–92 ms) and within 3% at stage 500.

### Workload modes (top 200 users)

| Run | Kind | Peak | Status | Requests | Iterations | HTTP p95 | Client UIDL avg | Server UIDL mean | GC | Checks failing |
|---|---|---:|---|---:|---:|---:|---:|---:|---:|---|
| Stress 100 → 200 → 300 | stress | 300 | passed | 164,667 | 5,956 | 366 ms | 69 ms | 4.3 ms | 1.1% | generator health |
| Spike 20 → 200 → 20 | spike | 200 | passed | 65,758 | 2,380 | 253 ms | 59 ms | 4.3 ms | 0.4% | generator health |
| Endurance 100 for 10 m | soak | 100 | passed | 126,911 | 4,594 | 62 ms | 11 ms | 3.3 ms | 0.5% | generator health |
| Noisy neighbour, balanced | custom | 120 | passed | 36,494 | 1,320 | 76 ms | 13 ms | 3.4 ms | 0.5% | (not staged) |
| Noisy neighbour, umbrella 70% | custom | 300 | passed | 63,010 | 2,278 | 1,090 ms | 172 ms | 7.7 ms | 1.1% | (not staged) |

All five runs had 0 HTTP failures, checks 100%, business outcome 100%, 0 service errors, 0 rollbacks,
0 deadlocks and all three invariants (`stockMismatches`, `crossTenantViolations`, `invoiceTotalMismatches`) at 0.

**Noisy neighbour** (quiet tenants have 30 users in both runs):

| Tenant | Share balanced → skewed | Iterations | Request p95 | Ratio |
|---|---|---|---|---:|
| acme | 25% → 10% | 329 → 225 | 74 → 1,127 ms | 15.2× |
| globex | 25% → 10% | 329 → 226 | 80 → 1,084 ms | 13.6× |
| initech | 25% → 10% | 331 → 226 | 78 → 1,097 ms | 14.0× |
| umbrella (noisy) | 25% → 70% | 331 → 1,601 | 74 → 1,080 ms | 14.7× |

The quiet tenants' p95 rose as much as the noisy tenant's. The server's mean UIDL time only went from 3.4 to
7.7 ms, so most of the rise is generator queuing on the shared host. **This run does not show whether the
application isolates tenants;** it has to be repeated with dedicated generators.

### Findings across all runs

- **Generator saturation** on every run. This is the reason no stage verified.
- **Retained sessions.** After each run, about one session per iteration of the last 10 minutes was still active
  (for example 1,521 after stage 100 and 5,956 after stress). The journeys log out, but one session per iteration
  stays until `server.servlet.session.timeout` (10 m in the sample), as already seen in the PoC
  ([poc-results.md](poc-results.md)). At 10,000 users this multiplies session memory by the iterations per
  timeout window.
- **Session memory.** Measured 41–82 KiB heap per session; the projection for 10,000 concurrent users is
  427–830 MiB of the 2 GiB heap (21–41%).
- **No database bottleneck at these loads.** Cache hit ratio > 99.99%, no slow-SQL finding, 20 pool connections
  at each snapshot, 0 lock waits. The costliest statement was the customer search (about 8 ms mean).

## Pending on dedicated hardware

| Item | Why it is pending |
|---|---|
| Stages 1,000, 2,500, 5,000, 10,000 | Not run; the generators were already saturated at 100 users on this host |
| Re-run of stages 100 and 500 | Needs unsaturated generators for `generator-health` and `response-time` to pass |
| Stress to 15,000, spike to 10,000, 8-hour soak at 5,000 | Templates in `profiles/` are ready; not run |
| Noisy-neighbour conclusion | The result above is dominated by generator queuing |
| Real browser users at scale | Phase 5 verified 3 users; the 10,000 profile asks for 100 |

Suggested setup: generators on separate hosts sized by `recommendedMaxVus` from these runs, which was 42 VUs per
worker at stage 100 on this host. The application and PostgreSQL go on their own hosts as well. Run with
`sharedHost=false`.

## Verification of the tooling

- `CapacityReportTest`: stage placement, the chain rule, not-run stages, negative control, and attribution of
  failures to the right check (including invariant violations).
- `ReportEngineTest.applicationInvariantViolationsAreCritical`, `ProfileTemplatesTest` (every template is a valid
  `POST /profiles` body with a peak of at least 5,000 users), and `WorkloadSchedulerTest` (tenant split and tie
  rotation).
- The runs above, executed with the commands in [Running it](#running-it).
