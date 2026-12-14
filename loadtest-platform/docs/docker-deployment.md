# Docker Deployment (Phase 2)

Everything runs from one file, `docker/compose.yaml`, which uses Compose profiles. All images are open source and
pinned to exact versions.

> **Status:** these files are statically validated ([phase2-validation.md](phase2-validation.md)) but have
> **not yet been started on a Docker host**. That runtime check is listed under "First start" below.

## Services and profiles

| Profile | Service | Image | Purpose | Port on host (default bind `127.0.0.1`) |
|---|---|---|---|---|
| *(default)* | `platform-db` | `postgres:18.7` | The platform's own database (schema `platform`) | 5433 |
| *(default)* | `platform-migrate` | `flyway/flyway:12.4.0-alpine` | One-shot Flyway migration of `platform-db/src/main/resources/db/migration` | — |
| *(default)* | `control-plane` | `loadtest/control-plane` (built locally) | REST API (`/api/v1`) and Vaadin admin UI; see [control-plane.md](control-plane.md) | 8090 |
| *(default)* | `prometheus` | `prom/prometheus:v3.16.0` | Scrapes metrics and receives k6 remote writes; loads alert/recording rules | 9090 |
| *(default)* | `otel-collector` | `loadtest/otel-collector` (built locally from `otel/opentelemetry-collector-contrib:0.166.0` + `alpine:3.24.4`) | Receives OTLP and exposes it to Prometheus | 4317, 4318 |
| *(default)* | `grafana` | `grafana/grafana:13.3.2` (OSS) | Dashboards *Vaadin load test* and *Load test infrastructure* | 3000 |
| `sample` | `app-db` | `postgres:18.7` | Database of the sample application, with `pg_stat_statements` | — |
| `sample` | `crm-app` | `loadtest/sample-crm-app` (built locally) | The sample application under test | 8080 |
| `sample` | `postgres-exporter` | `prometheuscommunity/postgres-exporter:v0.21.1` | Reads app-db statistics using the read-only `crm_monitor` role | — |
| `load` | `k6` | `grafana/k6:2.4.0` | Protocol load generator, pushing results to Prometheus | — |
| `workers` | `k6-worker` | `loadtest/k6-worker` (built; k6 2.4.0 on Temurin 21 JRE) | Worker agents that run their execution segment of control-plane runs; scale with `--scale k6-worker=N` ([k6-worker.md](k6-worker.md)) | — |
| `workers` | `browser-worker` | `loadtest/browser-worker` (built; Playwright Java 1.63.0 image) | Real-browser users for Playwright scenarios; scale with `--scale browser-worker=N` ([browser-worker.md](browser-worker.md)) | — |
| `host-metrics` | `cadvisor` | `ghcr.io/google/cadvisor:v0.61.1` | CPU and memory per Compose service, used for generator saturation alerts | — |
| `host-metrics` | `node-exporter` | `prom/node-exporter:v1.13.1` | Host CPU, memory, disk and network | — |

Why `crm-app` builds a custom image: the collector image is distroless, so it has no shell and Docker cannot run a
health check inside it. The custom image copies the unchanged upstream binary onto Alpine so that `wget` is available.

### Networks

- **`platform-net`:** `platform-db`, `platform-migrate`, `control-plane`, `grafana`, `cadvisor` and `node-exporter`.
- **`sut-net`** (system under test): `app-db`, `crm-app` and `postgres-exporter`.
- **Both networks:** only `prometheus`, `otel-collector` and `k6`.

As a result, the application cannot reach the platform database, and the platform cannot reach the application
database except through the exporter.

### Health checks, restart policy and limits

| Concern | Setting |
|---|---|
| Restart, long-running services | `restart: unless-stopped` |
| Restart, `platform-migrate` and `k6` | `restart: "no"` (one-shot jobs) |
| Health check, databases | `pg_isready` |
| Health check, Prometheus | `/-/ready` |
| Health check, Grafana | `/api/health` |
| Health check, collector | `health_check` extension on port 13133 |
| Health check, exporters | `/metrics` |
| Health check, application | `/actuator/health/readiness` |
| Health check, cAdvisor | the health check built into its image |
| Resource limits | every service has `deploy.resources.limits`; override them in `docker/.env` (`*_CPUS`, `*_MEMORY`) |
| Logs | `json-file` driver, 3 files of `LOG_MAX_SIZE` (default 20 MB) each |

## Installation

**Prerequisites:**
- Docker Engine 24+ with Compose v2.20+ (needed for `depends_on.required`), or Docker Desktop.
- JDK 25+ and Maven, to build the sample app jar.

```powershell
cd loadtest-platform
.\scripts\new-docker-secrets.ps1                     # creates docker/secrets/* (git-ignored), random values
copy docker\.env.example docker\.env                 # optional: ports, limits, k6 settings (no passwords)
$env:MAVEN_OPTS='--sun-misc-unsafe-memory-access=allow'
cmd /c "mvn -B -q -pl control-plane -am package -DskipTests"    # control plane jar (default profile)
cmd /c "mvn -B -q -pl samples/crm-app -am package -DskipTests"   # only for the sample profile
.\scripts\convert-recording.ps1                      # only for the load profile: generates target/k6 scripts
```

On Linux, run `chmod 700 docker/secrets && chmod 644 docker/secrets/*`. Compose file secrets are bind mounts
that keep the host file permissions, and the containers run as different users: postgres 999, grafana 472, k6,
exporter, and so on.

## Operation

```bash
# Platform core: database (migrated), control plane, Prometheus, collector, Grafana
docker compose -f docker/compose.yaml up -d --build

# Add the sample application under test
docker compose -f docker/compose.yaml --profile sample up -d --build

# Run a load test (VUS / DURATION / RAMP_UP from docker/.env or the environment)
VUS=50 DURATION=5m docker compose -f docker/compose.yaml --profile sample --profile load run --rm k6

# Test an application that runs elsewhere (no sample profile)
BASE_URL=https://staging.example.com K6_SCRIPTS_DIR=/path/to/scripts \
  docker compose -f docker/compose.yaml --profile load run --rm k6

# Generator and host resource metrics (Linux Docker hosts)
docker compose -f docker/compose.yaml --profile host-metrics up -d

docker compose -f docker/compose.yaml ps            # health status
docker compose -f docker/compose.yaml logs -f crm-app
docker compose -f docker/compose.yaml down          # keeps volumes; add -v to delete all data
```

**Where to look after startup:**
- **Grafana** at http://localhost:3000. The user is `admin`; the password is in `docker/secrets/grafana_admin_password`.
- **Control plane** at http://localhost:8090 (admin UI; API under `/api/v1`). Users `admin` and `worker`; the
  passwords are in `docker/secrets/control_plane_*_password`. Its management port 8091 is not published.
- **Prometheus** at http://localhost:9090. Rules are in `prometheus/rules/`. Alerts:
  - `LoadGeneratorCpuSaturated`
  - `LoadGeneratorDroppingIterations`
  - `HostCpuSaturated`
  - `VaadinApplicationErrors`
  - `PlatformComponentDown`
  - `DatabaseConnectionsNearLimit`, `DatabaseLockWaits`, `ConnectionPoolExhausted` (from the instrumentation
    starter, [instrumentation.md](instrumentation.md))
- **Traces:** `crm-app` sends OTLP spans to `otel-collector` (`CRM_TRACING_EXPORT`, default `true`;
  `CRM_TRACING_SAMPLING`, default `0.1`). The collector only logs them (`debug` exporter) until a trace backend
  exporter is added to `otel-collector/config.yaml`.
- **Platform database** at `localhost:5433`, database `loadtest`, user `loadtest`, schema `platform`. The
  migration history is in `platform.flyway_schema_history`.

### Secrets

| Secret file | Used by | How it reaches the container |
|---|---|---|
| `platform_db_password` | platform-db, platform-migrate | `POSTGRES_PASSWORD_FILE`; for Flyway, a `sh` wrapper sets `FLYWAY_PASSWORD` |
| `app_db_password` | app-db, crm-app | `POSTGRES_PASSWORD_FILE`; the app reads it as a Spring configtree property `CRM_DB_PASSWORD` |
| `app_db_monitor_password` | app-db init, postgres-exporter | The init script creates role `crm_monitor` with `pg_monitor`; the exporter reads `DATA_SOURCE_PASS_FILE` |
| `crm_test_password` | crm-app, k6 | Spring configtree `CRM_TEST_PASSWORD`; for k6, a `sh` wrapper sets `CRM_TEST_PASSWORD` |
| `grafana_admin_password` | grafana | `GF_SECURITY_ADMIN_PASSWORD__FILE` |
| `platform_db_password` | control-plane | Spring configtree `PLATFORM_DB_PASSWORD` |
| `control_plane_admin_password`, `control_plane_worker_password` | control-plane | Spring configtree `CONTROL_PLANE_ADMIN_PASSWORD` / `CONTROL_PLANE_WORKER_PASSWORD` (12+ characters; kept in memory only as BCrypt hashes) |

- No password appears in `compose.yaml`, in `.env`, or in `docker compose config` output; `validate-docker.ps1`
  checks this.
- `crm_test_password` is the same value as `.secrets/crm-test-password`, so the local scripts and Docker share
  the same test accounts.

**Rotating a database password:** PostgreSQL applies `POSTGRES_PASSWORD_FILE` and the init scripts only when the
volume is first created. To rotate later:
1. Run `ALTER ROLE ... PASSWORD ...` in the database.
2. Update the secret file.
3. Restart the services that use it.

### Backup and retention

| Data | Volume | Backup |
|---|---|---|
| Platform data | `platform-db-data` | `docker compose exec platform-db pg_dump -U loadtest -n platform loadtest > platform.sql` |
| Metrics | `prometheus-data` | Kept for `PROMETHEUS_RETENTION` (default 15d). Run summaries are stored permanently in `platform.run_metric` once Phase 3 ingests them. |
| Grafana state | `grafana-data` | Dashboards are provisioned from files, so only user preferences live here. |

### Multi-host layout

For results that reflect the application rather than the machine, keep the load generator off the application host:

- **Host A** (platform): the default profile.
- **Host B** (load generator): run k6 only, sending results to host A:
  ```bash
  BASE_URL=https://app.example.com K6_PROMETHEUS_RW_SERVER_URL=http://host-a:9090/api/v1/write \
    docker compose -f docker/compose.yaml --profile load run --rm --no-deps k6
  ```
  Add `--profile host-metrics up -d cadvisor node-exporter` on host B, and scrape them from host A, to watch
  generator health.
- **The application** runs on its own infrastructure. Publish its actuator port only to host A.
- If you set `BIND_ADDRESS=0.0.0.0` on host A, do it behind a firewall or a TLS reverse proxy. Grafana and
  Prometheus have no TLS in this setup.

**Control-plane runs on several generator hosts (Phase 4):** on each generator host, start workers that point at
host A:
- set `WORKER_CONTROL_PLANE_URL` (environment or `docker/.env`) to host A's API, e.g. `http://host-a:8090`;
- provide the worker password as the `control_plane_worker_password` secret;
- run `docker compose -f docker/compose.yaml --profile workers up -d --no-deps --scale k6-worker=N k6-worker`.

The control plane splits each run across all healthy workers using k6 execution segments.

**Browser workers (Phase 5):** service `browser-worker` (profile `workers`) runs real Chromium browsers for
Playwright scenarios. Scale it with `--scale browser-worker=N browser-worker`.
- The image is `loadtest/browser-worker`, built on `mcr.microsoft.com/playwright/java:v1.63.0-noble`.
- Size it with `BROWSER_WORKER_MAX_VUS`, `BROWSER_WORKER_CPUS`, `BROWSER_WORKER_MEMORY` and `BROWSER_WORKER_SHM`.
  Budget about 1 CPU and 500 MB per browser user.
- Details are in [browser-worker.md](browser-worker.md).

Not yet run on Docker: the worker image and its health check are statically validated only. The same flow was
verified without Docker (`scripts/e2e-local.ps1`).

**Dedicated generator hosts (Phase 7):** `docker/compose.workers.yaml` runs only workers. It needs no database,
Prometheus or Grafana on the generator host.
```bash
cd loadtest-platform   # docker/secrets/control_plane_worker_password and the scenario secrets must exist
export WORKER_CONTROL_PLANE_URL=http://platform-host:8090
export K6_PROMETHEUS_RW_SERVER_URL=http://platform-host:9090/api/v1/write
docker compose -f docker/compose.workers.yaml --profile k6 up -d --scale k6-worker=2
docker compose -f docker/compose.workers.yaml --profile browser up -d --scale browser-worker=1
docker compose -f docker/compose.workers.yaml --profile host-metrics up -d   # node-exporter on :9100 (Linux)
```
- **Required variables.** Both URLs must be set; `config` fails otherwise. They can also go in `docker/.env`
  (see `.env.example`).
- **Platform host.** It must expose the control plane (8090) and Prometheus remote-write (9090) to the generator
  hosts. Set `BIND_ADDRESS` to a private interface and firewall it, because neither port has TLS. To scrape
  node-exporter, the generator host needs `BIND_ADDRESS` set as well.
- **Saturation.** `WORKER_CPU_SATURATION` (default 0.85) sets the CPU p90 above which a worker reports itself
  saturated. A saturated worker adds a warning to the run's status reason; set `K6_WORKER_MAX_VUS` from its
  `recommendedMaxVus`.
- **Coordinated start.** All workers start their share at the same moment, the run's `startAt`. Runs merge
  percentiles across workers into scope `run`. See [control-plane.md](control-plane.md).

`scripts/validate-docker.ps1` checks this file:
- it fails without the URLs and renders for each profile;
- images are pinned and no secrets are inlined;
- health checks, limits and loopback-only ports are present.

## First start: runtime checklist (not yet executed)

1. `docker compose -f docker/compose.yaml --profile sample up -d --build`, then `ps`: every service shows
   `healthy`, and `platform-migrate` shows `exited (0)`.
2. `docker compose logs platform-migrate` reports "Successfully applied 6 migrations". Running `up` again applies 0.
3. Prometheus `/targets`: `prometheus`, `otel-collector`, `control-plane`, `crm-app` and `postgres-exporter` are UP.
4. Querying `pg_stat_statements_calls_total` returns series; `crm_monitor` can read statistics but not tables.
5. `--profile load run --rm k6` with `VUS=10 DURATION=1m` exits 0. In Grafana, *Vaadin load test* shows VUs, UIDL
   latency and saves; the *Instrumentation* row shows Vaadin/JDBC/service p95, session memory, `db_server_*` and
   Tomcat threads.
6. With `--profile host-metrics` on Linux, *Load test infrastructure* shows CPU and memory per service. Setting
   `K6_CPUS=0.2` should make `LoadGeneratorCpuSaturated` fire.
7. Log in to Grafana with the password from the secret file; anonymous access is refused.
8. `control-plane` is `healthy`; it starts only after `platform-migrate` exits 0 and does not migrate itself
   (`CONTROL_PLANE_MIGRATE=false`). `curl -i localhost:8090/api/v1/runs` returns 401, the same call with
   `-u admin:<secret>` returns 200, and the admin UI at http://localhost:8090 accepts the `admin` secret.
