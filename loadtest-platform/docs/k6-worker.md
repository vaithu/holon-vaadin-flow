# k6 Worker and Load Engine (Phase 4)

Module `k6-worker/` (plain Java 25, Jackson 3, no Spring). A worker is a small agent next to a k6 binary. It
registers with the control plane, takes its share of a run, runs k6 and reports back. The control plane decides
*who* runs *how much*; the worker turns that into a k6 command.

```
control plane ──assignment──▶ k6 worker ──k6 run --execution-segment──▶ application under test
     ▲                           │
     └── status, k6 summary, ────┘
         before/after evidence
```

## Running

```powershell
cd loadtest-platform
$env:MAVEN_OPTS='--sun-misc-unsafe-memory-access=allow'
cmd /c "mvn -B -q -pl control-plane,k6-worker -am package -DskipTests"

$env:WORKER_CONTROL_PLANE_URL='http://localhost:8090'
$env:WORKER_PASSWORD_FILE='<file containing the control plane worker password>'
$env:WORKER_K6_BINARY='<path to k6.exe>'
java -jar k6-worker\target\k6-worker-0.1.0-SNAPSHOT.jar
```

**Docker:** use service `k6-worker` (profile `workers`):
`docker compose -f docker/compose.yaml --profile workers up -d --scale k6-worker=4`.
- The image is `eclipse-temurin:25-jre` plus the k6 binary copied from the pinned `grafana/k6:2.4.0` image.
- Each replica registers under its container host name.
- k6 writes to Prometheus through remote write.
- The container is healthy while `/work/.heartbeat` is less than 60 s old. The worker touches that file after
  every heartbeat the control plane accepts.

**Local end-to-end check (no Docker):** `scripts\e2e-local.ps1` (see [below](#verified-end-to-end)).

### Configuration (environment variables)

| Variable | Default | Meaning |
|---|---|---|
| `WORKER_CONTROL_PLANE_URL` | — (required) | Control plane base URL |
| `WORKER_USER` | `worker` | API user with the WORKER role |
| `WORKER_PASSWORD_FILE` / `WORKER_PASSWORD` | — (required) | Its password. Prefer the file (a Docker secret). The value is never logged and never passed to k6. |
| `WORKER_NAME` | host name | Unique worker name |
| `WORKER_HOST` | host name | Host reported to the control plane |
| `WORKER_MAX_VUS` | 500 | Capacity; the control plane allocates VUs in proportion to it |
| `WORKER_K6_BINARY` | `k6` | k6 executable |
| `WORKER_WORK_DIR` | `work` | Per-run working directories |
| `WORKER_K6_OUT` | none | Extra k6 output, e.g. `experimental-prometheus-rw` (`K6_PROMETHEUS_RW_*` pass through) |
| `WORKER_SECRETS_DIR` | `/run/secrets` | Directory for `docker-secret:` references |
| `WORKER_HEARTBEAT_SECONDS` | 10 | Heartbeat interval (the control plane marks a worker offline after 30 s) |
| `WORKER_POLL_SECONDS` | 5 | Assignment poll interval; also how often a running k6 checks for abort |
| `WORKER_EVIDENCE_WAIT_SECONDS` | 600 | Longest wait of the evidence worker for the others before the "after" snapshot |
| `WORKER_CPU_SATURATION` | 0.85 | CPU p90 above which this generator is reported saturated (0–1] |

## How a run executes

1. **Assignment.** `GET /workers/{id}/assignments` returns, per run:
   - the configuration snapshot;
   - `engineVus`, the VUs of the whole k6 engine across all its workers;
   - this worker's `executionSegment` (e.g. `1/2:1`) and the shared `executionSegmentSequence`. Segments are
     proportional to each worker's allocated VUs;
   - `captureEvidence`, true for exactly one worker per run;
   - `otherWorkersActive`.
2. **Plan** (`WorkloadScheduler`). The worker scales the workload profile to `engineVus` and splits it across the
   run's k6 scenarios by weight (largest remainder, at least 1 VU each).
   - With a `tenantDistribution`, each journey's share is split again across the tenants (largest remainder). Each
     tenant becomes its own k6 scenario `<journey>--<tenant>` with env `TENANT` and tag `tenant`. Ties in the
     remainder rotate from journey to journey (a running offset), so small splits stay balanced: 7/7/6 VUs over 4
     equal tenants give each tenant 5, not 6/6/6/2.
   - Each scenario gets the profile's executor with targets, VUs and rates multiplied by `share / peakVus`. A
     non-zero value never drops below 1.
   - Profile thresholds and the scenarios' assertion thresholds go into the generated options, for example
     `business_outcome_ok{scenario:customer-edit}: ['rate>=0.99']`.
3. **Files.** Artifacts are downloaded per scenario into `work/run-<n>-<id>/<scenario>/`, with each SHA-256
   verified; the recording itself is skipped. The worker then generates a wrapper `run.js` that:
   - imports each scenario module;
   - exports `options`;
   - calls each module's `setup()` and `default()` through `exec` functions.

   `open()` paths in a module resolve relative to that module, so each scenario's CSVs stay next to its script.
4. **Secrets.** Each `secrets: [{env, credential}]` entry of a scenario is resolved from the environment's
   credential reference (`env:`, `file:` or `docker-secret:`; `vault:` is not supported yet) and put into the k6
   **process environment**. Secrets never appear on the command line or in files. `WORKER_*` variables are
   removed from k6's environment.
5. **Coordinated start and run.** The worker reports `ready` and waits at the start barrier (see
   [control-plane.md](control-plane.md), "Coordinated start"). It then runs
   `k6 run --quiet --execution-segment … --execution-segment-sequence … --summary-export … --tag run_id=… --tag worker=… --out json=-`.
   - The `json=-` sample stream on k6's stdout is read in-process (`K6SampleStream`). Only metrics defined on the
     control plane are accumulated into an HdrHistogram per trend (`MetricAccumulator`).
   - Non-JSON stdout lines (banner, end-of-test summary) go to `k6-stdout.txt`; stderr goes to `k6-output.txt`.
   - `--quiet` is required: without a TTY, k6 prints progress lines to stdout, and these split JSON lines. Before
     the fix, the e2e lost 11–13 points per worker.

   While k6 runs, the worker re-checks its assignment on every poll. If the run is aborted or the worker was
   declared lost, k6 is stopped (forcibly after 30 s).
6. **Report.**
   - The worker posts `summary.json` to `POST /runs/{id}/results/k6-summary` with scope `worker:<name>`.
   - It uploads its partial to `POST /runs/{id}/results/partials`. The control plane merges every worker's
     partial into scope `run` (exact counts, histogram-merged percentiles).
   - It adds `health.capacity`: CPU avg/p90/max, memory, heap, network, `saturated` and `recommendedMaxVus`. See
     "Generator capacity" below.
   - It then reports `finished` with `thresholdsPassed`: k6 exit code 0 means passed and 99 means thresholds
     crossed. Any other outcome is reported as `failed` with the exit code and error.
   - Health also carries `samplePoints`, `sampleParseErrors`, `runMetricsMerged` (or `partialsError`),
     `readyWaitMillis` and `startLateMillis`.
   - When every worker of the run has reported, the control plane completes the run:
     - `passed` when all thresholds passed;
     - `failed` when any worker crossed a threshold;
     - `error` when any worker failed or went offline.
7. **Evidence.**
   - The evidence worker captures `before` from the environment's `evidenceUrl` (no credentials sent) before
     starting k6.
   - It captures `after` only once `otherWorkersActive` is 0, or after `WORKER_EVIDENCE_WAIT_SECONDS`. That way
     the snapshot includes the work of every worker.
   - It keeps the run open by reporting its own final status last.

A worker that restarts while its share was `running` reports that share `failed`, because its k6 process is gone.

### Generator capacity

`CapacityMonitor` samples the generator once per second during the run: host or container CPU and memory, process
CPU and heap, and on Linux network bytes.
- **Saturated** means CPU p90 is above `WORKER_CPU_SATURATION` (default 0.85) or memory use is above 90%. A
  saturated generator adds its own queueing to every latency.
- **`recommendedMaxVus`** = assigned VUs × threshold / CPU p90. It is a linear estimate for setting
  `WORKER_MAX_VUS`.
- **Dropped iterations** (arrival-rate executors) are only reported as a warning. A slow system under test causes
  them too, so they do not mark the generator saturated. This deviates from the approved design.
- CPU is measured host-wide or container-wide. When the generator shares its host with the application (as in the
  local e2e), every worker is flagged. The flag is only meaningful on dedicated generator hosts.
- CPU and memory are also stored as `worker_cpu_usage` and `worker_memory_usage` (scope `worker:<name>`).
  Heartbeats carry live values while a run is in progress.

### Data partitioning across workers

k6 numbers VUs and iterations across execution segments, so `exec.vu.idInTest` and
`exec.scenario.iterationInTest` stay unique over all workers. This was verified with k6 v2.4.0:
- worker `0:1/2` got VUs 1 and 3 and iterations 0, 2, 4, …;
- worker `1/2:1` got VUs 2 and 4 and iterations 1, 3, 5, ….

Generated scripts pick users by `idInTest` and data rows by `iterationInTest`, so two workers never edit the same
row at the same time while rows last (technical-risks.md #10). `SharedArray` names are prefixed with the scenario,
so several scenarios in one wrapper do not share data.

## Recording import

`POST /applications/{app}/scenarios/{key}/recordings` (multipart) imports a recording:
- **`har`:** the raw HAR.
- **`options`:** optional JSON with `converterId`, `parameters`, `expectTexts`, `passwordEnv`, `usernameField`,
  `passwordField`, `includeStatic` and `thinkTime`.
- **`files`:** test data CSVs named `<scenario>-users.csv` and `<scenario>-data.csv`, which the generated script
  reads by default.

The control plane then:
1. scrubs the HAR (cookies, authorization headers, tokens and password values);
2. converts it with the selected converter;
3. stores the script, `vaadin-k6.js`, the scrubbed `recording.har` and the CSVs as artifacts of a new immutable
   scenario version.

Extra files sent with a recording import must be data files: `.js` files and `recording.har` are rejected, so the
generated code and the scrubbed recording cannot be replaced. Hand-written scripts use
`POST …/scenarios/{key}/versions` (multipart: `version` JSON plus `files`). Workers list and download artifacts through
`GET /scenario-versions/{versionId}/artifacts[/{name}]`, and the response carries an `X-Content-SHA256` header.

## Verified end to end

`scripts\e2e-local.ps1` runs the whole chain without Docker:
1. starts the control plane (embedded PostgreSQL);
2. registers the sample CRM, an environment (`allowDestructive`, evidence URL) and a `test-users` credential
   reference `env:CRM_TEST_PASSWORD`;
3. uploads the raw recording together with the users and customer-data CSVs;
4. creates a 10-VU / 1-minute constant-VU profile;
5. starts two workers with `maxVus` 5 and runs the scenario.

Measured result (one Windows machine running the app, its database, the control plane and both workers;
think time 500–1500 ms):

| | e2e-k6-1 (segment `0:1/2`) | e2e-k6-2 (segment `1/2:1`) |
|---|---|---|
| Iterations | 50 | 50 |
| `business_outcome_ok` | 50 / 50 | 50 / 50 |
| HTTP requests / failed | 1,350 / 0 | 1,350 / 0 |
| Checks | 3,400 / 3,400 | 3,400 / 3,400 |
| `http_req_duration` p95 | 68.8 ms | 64.5 ms |
| Thresholds | passed | passed |

**Run status:** `passed`, completed automatically from the two worker reports.

**Server-side evidence** from the app's `loadtestevidence` endpoint (at the time of this run the audit counts were
top-level keys; since Phase 6 they are under the `crm` section, next to `vaadin`, `database`, `sessionMemory`
and `jvm` — see [instrumentation.md](instrumentation.md)):
- audited saves rose from 131 to 231, i.e. **100 saves for 100 successful iterations**;
- the evidence worker waited 2 s for the other worker before capturing `after`.

**Why the wait exists:** the first version took the `after` snapshot as soon as its own k6 ended. That run showed
99 saves for 100 outcomes, because the other worker was still finishing its last iteration.

**Repeat run** with the same settings and the final code:
- status `passed`;
- 50 + 48 iterations, `business_outcome_ok` 98/98, 0 failed requests;
- p95 77.7 ms and 82.7 ms;
- audited saves 231 → 329, i.e. 98 saves for 98 outcomes;
- PostgreSQL deadlocks and rollbacks unchanged at 0;
- both workers wrote `.heartbeat`.

### Phase 7: three workers, uneven split

`.\scripts\e2e-local.ps1 -Vus 30 -Duration 1m -WorkerMaxVus 5,10,15` ran on the same Windows laptop (8 cores; it
also ran the app, PostgreSQL and the control plane). Run `c268831e`, status `passed`.

| | e2e-k6-1 | e2e-k6-2 | e2e-k6-3 | merged `run` |
|---|---|---|---|---|
| VUs / segment | 5 / `0:1/6` | 10 / `1/6:1/2` | 15 / `1/2:1` | 30 |
| Ready wait / start late | 5,287 / 0 ms | 5,359 / 0 ms | 4,995 / 0 ms | |
| Samples streamed / parse errors | 8,115 / 0 | 17,215 / 0 | 24,213 / 0 | |
| `http_reqs` count | 1,150 | 2,450 | 3,450 | **7,050** (= sum) |
| `http_req_duration` avg | 33.72 ms | 31.50 ms | 34.68 ms | **33.42 ms** (= weighted avg) |
| `http_req_duration` p95 / p99 | 138.58 / 309.34 ms | 140.57 / 274.34 ms | 137.39 / 349.34 ms | **139.25 / 313.50 ms** |
| `http_req_duration` max | 1,215.06 ms | 567.34 ms | 1,257.71 ms | **1,257.71 ms** |
| CPU p90 / saturated / `recommendedMaxVus` | 1.0 / yes / 4 | 1.0 / yes / 8 | 1.0 / yes / 12 | |

What this shows:
- **Coordinated start:** all three workers started at the same `startAt`, about 5 s (the start delay) after the
  last one was ready.
- **Merged results:** each worker merged 34 run-level metrics. Counts, averages and maxima reconcile exactly with
  the per-worker k6 summaries. The merged percentiles lie within the workers' range, as expected for one
  distribution.
- **Saturation warning:** the status reason carried the saturation warning. It is correct here, because the
  laptop's CPU was the bottleneck: run the generators on dedicated hosts.
- **Data integrity:** audited saves rose by 282 and PostgreSQL deadlocks and rollbacks stayed at 0.

An earlier attempt found two defects, both fixed and covered by tests:
1. Run-level metrics were missing, because the worker read the wrong JSON field of the metric definitions
   (`ControlPlaneClientTest`).
2. The run count was 2 below the per-worker sum, because of k6 progress lines on stdout (`--quiet`, see step 5).

## Tests

| Test | What it covers |
|---|---|
| `WorkloadSchedulerTest` (8) | Weight split, executor scaling (VU and arrival-rate executors), thresholds, wrapper generation, script/secret validation, k6 environment without worker password, command line, evidence wait |
| `K6SampleStreamTest` | Parsing of the k6 JSON stream: declarations, points, filtering by wanted metrics, malformed lines |
| `CapacityMonitorTest`, `MetricAccumulatorTest`, `ControlPlaneClientTest` (worker-core) | Saturation and `recommendedMaxVus`, partial encoding with a decodable histogram, metric keys read from the control plane |
| `ExecutionSegmentsTest` (4, control plane) | Proportional segments and sequence |
| `ControlPlaneApiTest` (control plane) | Recording upload and artifacts, segment assignments, `otherWorkersActive`, auto-completion to passed/failed/error, start barrier, partials |

## Limitations

1. **Think time is per k6 process.** The vaadin-k6 runtime reads `ACTION_THINK_MS` and `PAGE_THINK_MS` once, so
   all scenarios in one run share the profile's think time (or the first scenario's).
2. **Start skew.** Workers start together at `startAt`. The remaining skew is the 500 ms ready poll plus network
   latency, reported per worker as `startLateMillis`.
3. **Run-level results** (scope `run`) are merged from partials. Percentiles are accurate to about 0.1%; gauge
   maxima are summed (an upper bound). Only metrics defined in `metric_definition` are merged. The per-worker k6
   summaries are still stored under `worker:<name>`.
4. **Threshold sub-metrics** (e.g. `business_outcome_ok{scenario:…}`) are evaluated by k6 and reflected in
   `thresholdsPassed`, but are not stored as separate metrics.
5. **`vault:` references are not resolved** yet.
6. **Playwright scenarios** are skipped by the k6 worker; the browser worker runs them
   ([browser-worker.md](browser-worker.md)).
