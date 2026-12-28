# Phase 2 Validation

These are the actual results from 2026-11-28 on the build workstation (Windows, i7-6820HQ, JDK 25.0.4). This
machine has **no container runtime**: no Docker, Podman, or WSL. So validation here is static plus real-database
tests. Starting the containers is the open item; see the checklist in [docker-deployment.md](docker-deployment.md).

## Tools

`scripts/install-validation-tools.ps1` downloaded the tools below from their official GitHub releases. Each
download was SHA-256 verified against the published checksums.

| Tool | Version | Used for |
|---|---|---|
| docker-compose | v5.8.1 | `config`: renders and validates `compose.yaml` against the Compose spec (no daemon needed) |
| promtool | 3.16.0 | `check config` and `test rules` |
| otelcol-contrib | 0.166.0 | `validate --config` |

Every image tag in `compose.yaml` was confirmed to exist on its registry: Docker Hub, or ghcr.io for cAdvisor.

## `scripts/validate-docker.ps1`

```
PASS  compose config [default]                  platform-db, platform-migrate, prometheus, grafana, otel-collector
PASS  compose config [sample]                   + app-db, crm-app, postgres-exporter
PASS  compose config [load]                     + k6
PASS  compose config [sample+load]
PASS  compose config [host-metrics]             + cadvisor, node-exporter
PASS  compose config [sample+load+host-metrics] 11 services
PASS  no secret values in rendered config
PASS  all images pinned (no :latest, no untagged)
PASS  every long-running service has a health check, restart policy and limits
PASS  databases are isolated on their own networks
PASS  published ports bind to 127.0.0.1 by default
PASS  promtool check config
PASS  promtool test rules
PASS  otelcol-contrib validate
PASS  Grafana dashboards are valid JSON with unique uids
PASS  shell scripts: LF line endings and executable bit
All static checks passed.
```

The first runs failed on three things. Each was fixed:

| Failure | Cause | Fix |
|---|---|---|
| `otelcol-contrib validate` | `resource_to_telemetry_conversion` is now disabled by a feature gate in 0.166.0 | Removed the option |
| `promtool test rules` | Floating-point result: 1.7999999999999998 vs 1.8 | Set `fuzzy_compare: true` |
| Shell script check | `10-monitoring.sh` had CRLF line endings, which would break `/bin/sh` in the container | Converted to LF; `.gitattributes` now enforces `*.sh eol=lf` |

**How the `$` escaping in compose commands was confirmed:** `docker compose config` prints `$$(cat …)` for the
k6 and Flyway `sh` wrappers. A control test interpolated a variable whose value contains a single `$`, and the
output showed `$$`. So the doubling comes from config output escaping, and containers receive a single `$`.

## Platform DB and app-db monitoring (`platform-db`, real PostgreSQL 18.7 via zonky)

```
Successfully applied 2 migrations to schema "platform", now at version v2
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 -- in PlatformSchemaTest
```

| Test | Verified |
|---|---|
| `allSpecEntitiesExist` | All 16 tables exist (spec §7 entities) |
| `metricDefinitionsAreSeeded` | V2 seed data is present |
| `secondMigrateIsANoOpAndValidates` | A second `migrate` applies 0 migrations, and `validate` passes |
| `constraintsProtectSafetyRulesAndHistory` | Rejected as expected: destructive production environments, a raw password as `secret_ref`, `UPDATE` on `scenario_version` (immutability trigger), comparing a run with itself, finish time before start time, metrics without a definition |
| `appDbMonitoringScriptGrantsStatisticsOnly` | Runs the real `docker/app-db/sql/monitoring.sql` with `shared_preload_libraries=pg_stat_statements`. `crm_monitor` can read `pg_stat_statements`, including postgres-exporter v0.21.1's PG17+ query shape. Reading the application table returns `42501 permission denied` |

## Sample application changes, verified by running the jar

**Setup:** the app was started with `CRM_TEST_PASSWORD` **unset**, and
`SPRING_CONFIG_IMPORT=optional:configtree:<dir>/` pointing at a directory holding a `CRM_TEST_PASSWORD` file.
This is the same mechanism the container uses with `/run/secrets/`.

| Check | Result |
|---|---|
| `GET /actuator/health/readiness` | `{"status":"UP"}` |
| `GET /actuator/health/liveness` | `{"status":"UP"}` (probes are now enabled) |
| k6 smoke run, 2 VUs × 1 iteration | `checks 100.00% 136 out of 136`, `business_outcome_ok 100.00% 2 out of 2`, `vaadin_logins 2`, `http_req_failed 0.00%` |

The logins can only succeed if the password reached the app through the configtree.

## Full build

`mvn -B verify` finished with BUILD SUCCESS. Tests: converter 8, Playwright support 2, platform-db 5.

## Secret hygiene

- `docker/secrets/` and `.secrets/` are git-ignored, and no secret file is tracked.
- A scan of all non-ignored files for the generated secret values found 0 hits.

## Not verified here (needs a Docker host)

- The containers actually start and become healthy.
  - Assumptions: the Grafana 13 image has `wget` or `curl`; the flyway and k6 images have `/bin/sh`.
- File-secret permissions on Linux hosts.
- cAdvisor label names in practice.
- End-to-end dashboards with k6 remote write.
- The 50-VU dashboard run from the plan.
