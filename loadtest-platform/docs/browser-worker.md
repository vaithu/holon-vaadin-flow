# Browser Worker and Browser Engine (Phase 5)

Module `browser-worker/` (plain Java 25, Playwright 1.63.0, Jackson 3, no Spring). Each browser user is a real
headless Chromium running a Java `BrowserScenario`. Browser users run alongside k6 protocol VUs in the same run, so
the run measures what a user sees (navigation timing, Vaadin round trips, console errors) while k6 creates the
volume.

```
control plane ──assignment──▶ browser worker ──N threads × (Playwright + Chromium)──▶ application under test
     ▲                           │
     └── status, browser_* ──────┘
         metrics, evidence
```

## Writing a scenario

A scenario is a class that implements `com.iyensoft.loadtest.playwright.BrowserScenario` (module
`playwright-support`). It has a public no-arg constructor. One `run(BrowserSession)` call is one iteration.

```java
public class CustomerEditScenario implements BrowserScenario {
	public void run(BrowserSession session) {
		Page page = session.page();
		String user = session.row("users").get("username");      // data set row for this user / iteration
		session.step("Authenticate", () -> {                       // timed as browser_step_duration
			page.navigate(session.baseUrl() + "/");
			page.getByLabel("Password").fill(session.secret("CRM_TEST_PASSWORD"));
			...
		});
	}
}
```

- **Steps:** `session.step(name, ...)` times a named step. Use a block lambda (`() -> { ...; }`) for void steps;
  an expression lambda that returns a value is ambiguous between `Runnable` and `Supplier`.
- **Data:** `session.hasData(name)` and `session.row(name)` read the CSV data sets of the scenario definition.
- **Secrets:** `session.secret(env)` returns a value resolved by the worker from the environment's credentials.
  Secrets never appear in the definition, the jar or the stored results.
- **Waiting for Vaadin:** `session.waitForVaadin()` waits until the Vaadin client has no pending server requests.
- **Failures:** an exception or a failed Playwright assertion ends the iteration as failed
  (`browser_workflow_ok = 0`).

The same class also runs as a normal JUnit test. `ScenarioSession.local(page).build()` gives it a session without
the platform. The sample `samples/crm-scenarios` is used both by the `CustomerEditScenarioIT` HAR recording and as
the uploaded jar.

**Packaging:** build a thin jar. Declare Playwright and `playwright-support` with `provided` scope; the worker
supplies them. Other dependencies must be shaded into the jar.

## Uploading

Upload the jar and its data sets as a scenario version, using multipart `version` plus `files` parts on
`POST /api/v1/applications/{app}/scenarios/{key}/versions`:

```json
{ "definition": { "formatVersion": 1, "engine": "playwright",
    "script": { "type": "playwright-java", "ref": "sample-crm-scenarios.jar",
                "className": "com.iyensoft.loadtest.sample.crm.scenarios.CustomerEditScenario" },
    "data": { "users": { "source": "browser-users.csv", "partition": "per-vu" },
              "customers": { "source": "browser-customers.csv", "partition": "per-iteration" } },
    "secrets": [ { "env": "CRM_TEST_PASSWORD", "credential": "test-users" } ],
    "thinkTime": { "pageMs": 1000 },
    "assertions": [ { "metric": "browser_lcp", "stat": "p95", "max": 2500 } ] } }
```

- **Validation:**
  - `script.ref` must name a `.jar`.
  - `script.className` is required and must be a fully qualified name.
  - `script.type`, if present, must be `playwright-java`.
- **Pause between iterations:** taken from the scenario's `thinkTime.pageMs`, else the profile's `thinkTime.pageMs`,
  else 1000 ms.
- **Assertions:** assertions on `browser_*` metrics become worker thresholds. If none targets
  `browser_workflow_ok`, `browser_workflow_ok rate >= 0.99` is added.

**Sizing a run:** `browserUsers` is set on the run (or in the profile definition) and is separate from the profile's
k6 VUs. The maximum is 1,000. A run with Playwright scenarios and `browserUsers` 0 is refused. The control plane
gives k6 scenarios `peakVus` and Playwright scenarios `browserUsers`, then divides each among that engine's workers
in proportion to their `maxVus`.

## How it runs

For each assignment the worker:

1. Downloads the artifacts with SHA-256 verification.
2. Loads the jar in its own class loader, whose parent is the worker's class loader.
3. Reads the CSV data sets and resolves secrets, then reports `ready` and waits at the coordinated start barrier
   shared with the k6 workers ([control-plane.md](control-plane.md), "Coordinated start").
4. Starts one thread per browser user, spreading the starts over a ramp of min(60 s, duration / 10).
5. For each user thread:
   - creates its own `Playwright` and `Browser`, because Playwright Java is not thread-safe;
   - uses a fresh browser context (1366 × 768) per iteration, so cookies and sessions never carry over.
6. Picks the scenario for an iteration by weighted round robin.
7. Assigns data rows without overlap across workers:
   - user indexes start at `round(segmentStart × engineVus)`;
   - iteration numbers are `local × workerCount + workerIndex`.
8. Stops at the run duration, or on abort, then waits up to 90 s for open iterations to drain.
9. Posts aggregated metrics and health, evaluates thresholds and reports `finished`. The worker named by the
   control plane also captures before and after evidence.
10. Uploads a mergeable partial (`POST /runs/{id}/results/partials`) and adds `health.capacity` (generator CPU
    and memory, `saturated`, `recommendedMaxVus`; see [k6-worker.md](k6-worker.md), "Generator capacity").

Error samples are stored in the worker health. They keep at most 10 distinct messages of up to 400 characters
each, with Playwright's call log removed and resolved secret values replaced by `***`.

## Metrics

All metrics use scope `worker:<name>`. Step durations use `worker:<name>/step:<step>`.

| Metric | Kind | Source |
|---|---|---|
| `browser_iterations` | counter | iterations run |
| `browser_workflow_ok` | rate | iterations that finished without an error |
| `browser_iteration_duration` | trend (ms) | wall time of `run()` |
| `browser_step_duration` | trend (ms) | per `session.step` |
| `browser_navigation_ttfb`, `browser_dom_content_loaded`, `browser_load` | trend (ms) | Navigation Timing of every document load |
| `browser_fcp`, `browser_lcp` | trend (ms) | Paint and Largest Contentful Paint |
| `browser_vaadin_roundtrip` | trend (ms) | each Vaadin UIDL request, from fetch/XHR start to response end |
| `browser_js_heap_used` | trend (bytes) | `performance.memory` at the end of an iteration (Chromium) |
| `browser_console_errors`, `browser_page_errors`, `browser_failed_requests` | counter | console `error`, uncaught exceptions, failed requests |
| `browser_users` | gauge | browser users of this worker |

Trends store `avg`, `min`, `med`, `p90`, `p95`, `p99`, `max` and `count` (percentiles interpolated like k6). They are
defined in migration `V5__browser_metrics.sql`; `browser_lcp` and `browser_step_duration` were already defined in V2.

Since Phase 7, the same samples also go into an HdrHistogram partial. With several browser workers, the control
plane merges them into scope `run` (and `run/step:<step>`), with percentiles accurate to about 0.1%.

## Running

```powershell
cd loadtest-platform
$env:MAVEN_OPTS='--sun-misc-unsafe-memory-access=allow'
cmd /c "mvn -B -q -pl control-plane,browser-worker,samples/crm-scenarios -am package -DskipTests"

$env:WORKER_CONTROL_PLANE_URL='http://localhost:8090'
$env:WORKER_PASSWORD_FILE='<file containing the control plane worker password>'
$env:WORKER_BROWSER_CHANNEL='msedge'            # an installed browser; omit to use Playwright's Chromium
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD='1'       # only with an installed channel
java -jar browser-worker\target\browser-worker-0.1.0-SNAPSHOT.jar
```

**Docker:** use service `browser-worker` (profile `workers`):
`docker compose -f docker/compose.yaml --profile workers up -d --scale browser-worker=2`.
- The image is `mcr.microsoft.com/playwright/java:v1.63.0-noble`, which ships the Chromium build that matches
  Playwright 1.63.0.
- The container runs with `init: true` and `shm_size` 1 GB, which Chromium needs.
- Health uses `/work/.heartbeat`, as for the k6 worker.

### Configuration (environment variables)

The `WORKER_*` variables shared with the k6 worker (control-plane URL, user, password file, name, heartbeat, poll and
work directory) are described in [k6-worker.md](k6-worker.md). In addition:

| Variable | Default | Meaning |
|---|---|---|
| `WORKER_MAX_VUS` | 10 | Concurrent browsers on this worker. Budget about 1 CPU and 500 MB of memory each. |
| `WORKER_BROWSER_CHANNEL` | (bundled Chromium) | `chrome`, `msedge`, … to launch an installed browser |
| `WORKER_HEADLESS` | `true` | `false` shows the browsers (debugging only) |
| `WORKER_ACTION_TIMEOUT_SECONDS` | 30 | Default timeout of Playwright actions and navigations |
| `WORKER_MAX_RAMP_SECONDS` | 60 | Longest time over which the worker staggers browser starts |

## Security

An uploaded jar runs as **trusted code** inside the worker JVM. It can read the worker's environment, files and
network. Only administrators can upload scenario versions. In addition:

- run browser workers in their own containers, which hold only the secrets their scenarios need;
- keep browser workers off the platform database network.

## Tests

| Test | Kind | Covers |
|---|---|---|
| `BrowserPlanTest` (5) | unit | Plan from an assignment: engine filter, data offsets, ramp, weighted pick, default assertion, validation |
| `MetricsTest` (4) | unit | Trend percentiles, rates, step scopes, JSON rows |
| `BrowserUserBrowserTest` (1) | real browser, opt-in | 2 Edge users against a local HTTP server: fresh context per iteration, a failing iteration, per-step metrics, secret redaction |

The real-browser test runs with `-Dloadtest.browserChannel=msedge` and `PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1`.

## Verified end to end

Verified with `scripts\e2e-local.ps1` against the sample CRM app (embedded PostgreSQL) on one Windows laptop. The
browser users ran in Edge, with 1-minute runs:

| Run | Command | Result |
|---|---|---|
| Browser only | `-BrowserOnly -BrowserUsers 3` | **passed**. 8 iterations, `browser_workflow_ok` 1.0, 0 failed requests and 0 page errors, 3 console errors. Server audit: 8 new saves. Median / p95: TTFB 66 / 743 ms, LCP 1,090 / 3,351 ms, Vaadin round trip 12 / 91 ms, iteration 15.6 / 26.1 s. |
| Mixed | `-Vus 10 -Workers 2 -BrowserUsers 3` | **passed**. The browser worker ran 3 users (3 iterations, workflow OK 1.0). The two k6 workers ran 5 VUs each on segments `0:1/2` and `1/2:1`, and both passed. Server audit: 79 new saves on 75 new customers, 0 deadlocks. |

Browser and k6 scenarios used disjoint users and customers. These are functional checks on a shared laptop, not
capacity numbers.

**Not yet verified:**
- the Docker image (no container runtime on the build machine);
- several browser workers in one run;
- browser load above a few users per host;
- the source of the 3 console errors in the browser-only run, which was not investigated.
