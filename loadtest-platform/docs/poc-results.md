# Proof-of-Concept Results

All numbers below are copied from actual runs on 2026-11-28 (k6 `summary.json`, the app's
`/actuator/loadtestevidence` endpoint and `pg_stat_database`). Nothing is extrapolated.

## Environment

| Item | Value |
|---|---|
| Machine | Single laptop: Intel Core i7-6820HQ (4 cores / 8 threads, 2.7 GHz), 32 GB RAM, Windows |
| JDK | OpenJDK 25.0.4 (bytecode target 21) |
| App | Sample CRM, Vaadin 25.3.1, Spring Boot 4.1.1, Hikari pool 20, default Tomcat settings, default JVM heap |
| Database | PostgreSQL 18.7 (zonky embedded), same machine, 10,000 customers |
| Load generator | k6 v2.4.0 (portable), **same machine as app and database** |
| Scenario | `customer-edit`: anonymous visit → login → search a customer → filter status → open row in grid → change credit limit → save → logout (27 requests, 18 UIDL round trips per iteration) |
| Think time | 1.5 s per action, 3 s per page, ±25 % jitter (except smoke run: 0) |

Because generator, app and database share 4 physical cores, the 500-VU run measures this laptop's saturation,
not the application's capacity.

## 1. Playwright recording

`CustomerEditScenarioIT` (JUnit 6 + Playwright, Edge) passed: `BUILD SUCCESS`, ~28 s. It logs in, searches,
filters, opens the record, sets the credit limit to 12345, saves, asserts the notification and the updated grid
cell, and logs out. HAR: 87 entries, ~2 MB. Server evidence after the run: 1 save, 1 distinct session, 1 customer
modified.

## 2. Conversion

`open-vaadin` converter: 27 requests replayed, 60 static requests skipped, 0 warnings. Generated script correlates
CSRF, security key, sync/client ids, grid item key (`s.key(9, 0)`), and parameterises search text and credit
limit from `customers.csv` (8,000 Active rows) and the user from `users.csv` (500 accounts).
Converter unit tests: `Tests run: 8, Failures: 0, Errors: 0`.

## 3. Load runs

| Run | VUs | Mode | Iterations | it/s | HTTP reqs | HTTP failed | Checks failed | UIDL ok | Business outcome ok |
|---|---|---|---|---|---|---|---|---|---|
| smoke | 1 | 1 iteration, no think | 1 | — | 27 | 0 % | 0 / 68 | 100 % | 1 / 1 |
| vu10 | 10 | 3 iterations each | 30 | 0.63 | 810 | 0 % | 0 / 2,040 | 100 % (540) | 30 / 30 |
| vu200 | 200 | 30 s ramp, 2 min hold | 1,508 | 8.56 | 40,716 | 0 % | 0 / 102,544 | 100 % (27,144) | 1,508 / 1,508 |
| vu500 | 500 | 60 s ramp, 2 min hold | 2,224 | 10.58 | 60,048 | 0 % | 0 / 151,232 | 100 % (40,032) | 2,224 / 2,224 |

### UIDL round-trip time (`vaadin_uidl_duration`, ms)

| Run | median | p90 | p95 | p99 | max | iteration median |
|---|---|---|---|---|---|---|
| smoke | 4.3 | 30.7 | 32.1 | 38.1 | 39.6 | 0.42 s |
| vu10 | 3.5 | 37.3 | 54.9 | 129.0 | 388.6 | 15.5 s |
| vu200 | 39.0 | 335.5 | 563.0 | 1,151.2 | 3,676.2 | 19.1 s |
| vu500 | 350.0 | 1,478.7 | 2,058.1 | 4,777.0 | 10,830.0 | 38.8 s |

## 4. Server-side and database evidence (delta per run)

| Run | k6 iterations | Audit saves | Distinct HTTP sessions in audit | Distinct users | Vaadin sessions created | Vaadin UIs created | `xact_commit` | `xact_rollback` | `tup_updated` |
|---|---|---|---|---|---|---|---|---|---|
| smoke | 1 | 1 | 1 | 1 | 2 | 3 | 13 | 0 | 1 |
| vu10 | 30 | 30 | 30 | 10 | 60 | 90 | 339 | 0 | 30 |
| vu200 | 1,508 | 1,508 | 1,508 | 200 | 3,016 | 4,524 | 15,035 | 0 | 1,529 |
| vu500 | 2,224 | 2,224 | 2,224 | 500 | 4,448 | 6,672 | 21,388 | 0 | 2,232 |

"Distinct users" is the cumulative number of distinct accounts in the audit table after the run.

Interpretation:

- **Every iteration produced exactly one committed business transaction** (audit saves = iterations) from its own
  authenticated HTTP session (distinct session hashes = iterations). This proves independent sessions and real
  server-side work, not replayed responses.
- **2 Vaadin sessions and 3 UIs per iteration**: login page session → authenticated session (Spring rotates the
  session on login) → login page again after logout. The final anonymous session stays alive until the 10-minute
  session timeout (`vaadinSessionsActive` was 3,763 after the 500-VU run), as it would for real users who leave
  the login page open.
- 0 optimistic-lock conflicts (`crm_customer_saves_total{outcome="conflict"} 0`) because each iteration edits a
  different customer row.
- `customersModified` grew less than iterations in later runs because data rows are reused across runs (rows already
  modified by earlier runs are counted once).

## 5. What this shows / does not show

Shows:
- Real Playwright interaction recorded to HAR, automatically converted, and replayed with correct Vaadin
  correlation by up to 500 concurrent protocol VUs with 0 % errors.
- Each VU iteration authenticates, drives real Vaadin server-side state, executes business logic, and commits to
  PostgreSQL — verified independently of k6.

Does not show:
- Any capacity figure for production hardware. The latency growth between 200 and 500 VUs (p95 563 ms →
  2,058 ms, throughput 8.6 → 10.6 it/s) is consistent with CPU saturation of a 4-core laptop also running k6 and
  PostgreSQL. Host CPU was not recorded; Phase 2 adds Prometheus/Grafana and separate hosts.
- 1,000–10,000 users (spec §15 stages 3–6): requires dedicated load generators and an app host.
- Real browser user load (Phase 5).

Raw files: `samples/crm-app/target/results/<timestamp>-<label>/` (`summary.json`, `k6-output.txt`,
`evidence-before.json`, `evidence-after.json`).
