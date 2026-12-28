# Vaadin Load Testing Platform — Phase 1 Proof of Concept

Self-hosted, open-source load testing for Vaadin Flow / Spring Boot applications.
This folder is the **Phase 1 (technical feasibility)** implementation of the Vaadin load-testing platform. It is
deliberately separate from the root Maven build.

| Document | Content |
|---|---|
| [docs/architecture.md](docs/architecture.md) | Components, data flow, design decisions |
| [docs/protocol-investigation.md](docs/protocol-investigation.md) | Vaadin 25 wire protocol as observed in a real recording |
| [docs/licensing-assessment.md](docs/licensing-assessment.md) | Licence of every component; why the converter is our own |
| [docs/poc-results.md](docs/poc-results.md) | Measured results (10 / 200 / 500 virtual users) with server-side evidence |
| [docs/technical-risks.md](docs/technical-risks.md) | Known limitations and risks |
| [docs/implementation-plan.md](docs/implementation-plan.md) | Phase plan and status |
| [docs/docker-deployment.md](docs/docker-deployment.md) | Docker installation, operation, secrets, profiles, multi-host |
| [docs/control-plane.md](docs/control-plane.md) | Phase 3 control plane: REST API, admin UI, security, formats, tests |
| [docs/k6-worker.md](docs/k6-worker.md) | Phase 4 load engine: k6 worker, scaling, execution segments, secrets, verified end-to-end run |
| [docs/browser-worker.md](docs/browser-worker.md) | Phase 5 browser engine: BrowserScenario jars, browser worker, browser metrics, verified runs |
| [docs/instrumentation.md](docs/instrumentation.md) | Phase 6 starter: Vaadin/JDBC/service/DB metrics, per-session memory estimates, evidence, tracing |
| [docs/reporting.md](docs/reporting.md) | Phase 8 run reports: bottleneck rules, comparison, downloads |
| [docs/validation.md](docs/validation.md) | Phase 9 validation: tenants, profile templates, capacity report, measured local results, pending stages |
| [docs/phase2-validation.md](docs/phase2-validation.md) | Phase 2 validation output |
| [docs/lessons-learnt.md](docs/lessons-learnt.md) | Pitfalls found load-testing the demo (sessions, heartbeats, think time, warm-up) and the pre-run checklist |

## Modules

| Path | Purpose |
|---|---|
| `playwright-support/` | Playwright helpers: HAR recording (`LoadTestRecording`) and the browser scenario API (`BrowserScenario`, `BrowserSession`, `PageProbe`) |
| `har-converter/` | Pluggable HAR → k6 converter (SPI); `open-vaadin` (Apache-2.0-compatible, ours) and optional `vaadin-official` adapter |
| `samples/crm-app/` | Vaadin 25.3 / Spring Boot 4.1 CRM application on PostgreSQL used as the system under test |
| `scripts/` | Windows PowerShell workflow (start → record → convert → run) |
| `docker/` | Compose deployment with profiles: platform core, `sample` app under test, `load` (k6), `workers` (k6 workers), `host-metrics` |
| `platform-db/` | Flyway migrations for the platform's own PostgreSQL schema (`platform`), tested against real PostgreSQL 18 |
| `control-plane/` | Spring Boot REST API (`/api/v1`) and Vaadin admin UI: applications, scenarios, recordings, profiles, runs, workers, results |
| `worker-core/` | Shared worker agent code: registration, heartbeat, assignments, artifacts, secrets, evidence |
| `k6-worker/` | Worker agent: registers with the control plane, runs its execution segment of a run with k6, reports results and evidence |
| `browser-worker/` | Worker agent running Playwright `BrowserScenario` jars as real headless browsers; posts `browser_*` metrics |
| `loadtest-spring-boot-starter/` | Auto-configuration added to the application under test: Vaadin, JDBC, service and database metrics, session-memory estimates, `loadtestevidence` endpoint |
| `samples/crm-scenarios/` | Sample CRM journeys (customer edit, inventory adjust, invoice create) as `BrowserScenario`s: used for the HAR recordings and uploaded as a jar for browser load |
| `profiles/` | Workload profile templates for 10,000 users (load, stress, spike, soak, noisy neighbour), posted as-is to `/api/v1/profiles` |

## Prerequisites

- JDK 25+ (tested with OpenJDK 25.0.4), Maven 3.9+; target apps must use Vaadin 25+
- Microsoft Edge or Chrome (Playwright `msedge` channel is used for recording)
- k6: portable binary in `tools/` (git-ignored) or on `PATH`. Download from
  https://github.com/grafana/k6/releases and verify the SHA-256.
- No Docker required for the local workflow; PostgreSQL is started embedded (`embedded-pg` profile).

## Local workflow (Windows PowerShell)

```powershell
cd load-test
$env:MAVEN_OPTS='--sun-misc-unsafe-memory-access=allow'
cmd /c "mvn -B -q -pl samples/crm-app -am package -DskipTests"   # app jar
cmd /c "mvn -B -q -pl har-converter package"                      # converter CLI + unit tests

.\scripts\start-sample-app.ps1          # app on :8080, actuator on 127.0.0.1:8082 (~90 s first start)
.\scripts\record-scenario.ps1           # Playwright scenario -> samples/crm-app/target/recordings/customer-edit.har
.\scripts\convert-recording.ps1         # HAR -> samples/crm-app/target/k6/customer-edit.js + test data CSVs
.\scripts\run-k6.ps1 -Vus 10 -Iterations 3                     # results in samples/crm-app/target/results/<run>
.\scripts\run-k6.ps1 -Vus 200 -Duration 2m -RampUp 30s
```

`env.ps1` generates a random password for the 2,000 test accounts on first use and keeps it in the git-ignored
`.secrets/` folder. The recorded HAR contains that password in clear text, so recordings stay in `target/`
and `*.har` is git-ignored. The generated k6 script reads the password from `CRM_TEST_PASSWORD` at run time.

Each `run-k6.ps1` result folder contains `summary.json`, `k6-output.txt`, and `evidence-before.json` /
`evidence-after.json` from the app's `loadtestevidence` actuator endpoint, so every run can be checked against
server-side and database facts.

### Through the control plane (Phase 4)

```powershell
cmd /c "mvn -B -q -pl control-plane,k6-worker -am install -DskipTests"
.\scripts\start-sample-app.ps1; .\scripts\record-scenario.ps1   # if not done yet
.\scripts\e2e-local.ps1 -Vus 10 -Duration 1m -Workers 2
```

To add real browser users (Phase 5), first build `browser-worker` and `samples/crm-scenarios`. Then run:
- `-BrowserUsers 3` for a mixed run;
- `-BrowserOnly -BrowserUsers 3` for a browser-only run.

See [docs/browser-worker.md](docs/browser-worker.md).

The script runs the whole chain:
1. starts the control plane (embedded PostgreSQL);
2. registers the app, environment and credential reference;
3. uploads the raw HAR (scrubbed and converted on import);
4. starts two k6 workers and runs the scenario.

It prints the run, the workers, the evidence and the stored metrics. Output goes to `target/e2e/`. See
[docs/k6-worker.md](docs/k6-worker.md).

### Validation (Phase 9)

```powershell
.\scripts\record-scenario.ps1 -TestClass InventoryAdjustScenarioIT; .\scripts\record-scenario.ps1 -TestClass InvoiceCreateScenarioIT
.\scripts\validate-capacity.ps1 -Stages 100,500 -Modes progressive,negative-control
```

`validate-capacity.ps1` writes a run plan and runs it with `e2e-local.ps1 -Plan`, ending in the capacity report
(`capacity-report.json/.html` in `-OutputDir`). See [docs/validation.md](docs/validation.md).

## Converter CLI

```text
java -jar har-converter/target/har-converter-0.1.0-SNAPSHOT-cli.jar --list
java -jar har-converter/target/har-converter-0.1.0-SNAPSHOT-cli.jar \
  --har customer-edit.har --out k6 --name customer-edit \
  --param "Customer 00042=search" --param "12345=creditLimit" \
  --expect-text "Customer saved" --password-env CRM_TEST_PASSWORD [--converter open-vaadin] [--include-static]
```

## Docker (Phase 2: statically validated, first start pending)

```powershell
.\scripts\new-docker-secrets.ps1                     # docker/secrets/* (git-ignored); no passwords in .env
docker compose -f docker/compose.yaml --profile sample up -d --build
docker compose -f docker/compose.yaml --profile sample --profile load run --rm k6
docker compose -f docker/compose.yaml --profile workers up -d --scale k6-worker=2   # k6 workers for the control plane
.\scripts\install-validation-tools.ps1               # once: compose, promtool, otelcol (SHA-256 verified)
.\scripts\validate-docker.ps1                        # static checks, no Docker daemon needed
```

See [docs/docker-deployment.md](docs/docker-deployment.md) and [docs/phase2-validation.md](docs/phase2-validation.md).
