# Application instrumentation (`loadtest-spring-boot-starter`)

Phase 6 deliverable (spec Module 5 *Application Instrumentation* and Module 6 *Database Monitoring*).
A Spring Boot auto-configuration that any Vaadin Flow / Spring Boot application under test adds as one
dependency. It is framework-neutral: no application classes, URLs or table names are hard-coded.

```xml
<dependency>
  <groupId>com.iyensoft.loadtest</groupId>
  <artifactId>loadtest-spring-boot-starter</artifactId>
</dependency>
```

Requirements: Spring Boot 4.1 with `spring-boot-starter-actuator` and a `MeterRegistry`
(e.g. `micrometer-registry-prometheus`). Vaadin and JDBC features switch on only when Vaadin
(`flow-server`) and `spring-jdbc` are on the classpath.

## What it measures

| Area | Meter (Prometheus name) | Tags | Notes |
|---|---|---|---|
| Vaadin requests | `vaadin.request` timer (`vaadin_request_seconds`) | `type` = uidl, init, heartbeat, push, webcomponent-resync, other; `error` | Via `VaadinRequestInterceptor`; server-side time of each Vaadin request. |
| Vaadin sessions | `vaadin.sessions.active`, `vaadin.sessions.created`, `vaadin.sessions.destroyed`, `vaadin.session.lifetime` | | |
| Vaadin UIs | `vaadin.ui.active`, `vaadin.ui.created` | | |
| JDBC | `jdbc.statement` timer (`jdbc_statement_seconds`) | `operation` = select, insert, update, delete, merge, with, call, ddl, transaction, other; `batch`; `error` | Every `DataSource` bean is wrapped; Hikari metrics and `unwrap()` keep working. |
| Services | `service.method` timer (`service_method_seconds`) | `class`, `method`, `error` | Opt-in by package (see below). Runs outside `@Transactional`, so it includes commit time. |
| Database server | `db.server.connections{state}`, `db.server.connections.max`, `db.server.lock.waits`, `db.server.cache.hit.ratio`, `db.server.transactions{outcome}`, `db.server.deadlocks`, `db.server.rows{operation}`, `db.server.temp` | `db.system` | Polled from the database's own statistics views. |
| Session memory | `vaadin.session.memory.serialized` summary (bytes), `vaadin.session.memory.heap.estimate` gauge (bytes), `vaadin.session.memory.samples{result}` | `result` = measured, busy, too_large, failed, closed | Opt-in **estimates**, see below. |
| UI component state | `loadtest.vaadin.ui.component.count` summary and `loadtest.vaadin.ui.component.count.max` gauge | None | Optional sampled count of server-side components below each UI root; not a byte or state-tree-node measurement. |

All timers are Micrometer `Observation`s, so with a tracing bridge on the classpath (e.g.
`spring-boot-starter-opentelemetry`) they also become spans: one trace shows the Vaadin request, the
service methods it called and every JDBC statement.

Enable percentile histograms per meter for p95/p99 in Prometheus:

```properties
management.metrics.distribution.percentiles-histogram.vaadin.request=true
management.metrics.distribution.percentiles-histogram.jdbc.statement=true
management.metrics.distribution.percentiles-histogram.service.method=true
# Tomcat thread/connection metrics (tomcat.threads.*) need the MBean registry:
server.tomcat.mbeanregistry.enabled=true
```

## Evidence endpoint

`GET /actuator/loadtestevidence` (expose it with `management.endpoints.web.exposure.include`). The
control plane captures it before and after every run (see [k6-worker.md](k6-worker.md)). One section per
`EvidenceContributor` bean, plus `capturedAt`:

| Section | Content |
|---|---|
| `vaadin` | sessionsCreated/Destroyed/Active, uisCreated/Active, sessionLifetimeMeanSeconds, request counts by type (including heartbeats) |
| `database` | system, connections by state and max, lock waits, deadlocks, commits/rollbacks, row counts, cache hit ratio, temp bytes and the **top statements** by total time (with `statementsAvailable` / `statementsUnavailableReason`) |
| `sessionMemory` | sampled serialized sizes, optional component-count samples, idle and last post-GC heap, heap-per-session estimate and a `method` note |
| `jvm` | heap, threads, GC count/time, CPUs, uptime |

A failing contributor yields `{"error": "..."}` for its own section only. Applications add business
evidence by declaring a bean:

```java
@Component
class CrmEvidenceContributor implements EvidenceContributor {
    public String name() { return "crm"; }
    public Object evidence() { return Map.of("ordersPlaced", jdbc.sql("SELECT count(*) FROM orders").query(Long.class).single()); }
}
```

### Data invariants

A section may contain an `invariants` object: check name → **current number of violations** (an
absolute count, not a counter). Use it for consistency rules that concurrency can break, e.g. stock
that no longer equals the sum of its movements, totals that differ from their lines, rows visible to
another tenant:

```json
"crm": { "invariants": { "stockMismatches": 0, "invoiceTotalMismatches": 0, "crossTenantViolations": 0 } }
```

Any value > 0 in the after snapshot raises the CRITICAL `invariant-violations` finding (evidence keyed
`section/check`, with the before value when present) and fails the capacity report's business-logic
check. With no `invariants` anywhere, the report lists data consistency under "not assessed".
Keep the queries cheap: they run twice per run, not continuously.

## Configuration (`loadtest.instrumentation.*`)

| Property | Default | Meaning |
|---|---|---|
| `enabled` | `true` | Master switch for everything below. |
| `vaadin.enabled` / `vaadin.requests` | `true` / `true` | Session/UI meters / per-request timer. |
| `jdbc.enabled` | `true` | Wrap `DataSource` beans with the statement timer. |
| `services.packages` | empty (off) | Package prefixes whose beans are timed, e.g. `com.example.app`. |
| `services.annotations` | `@Service`, `@Repository` | Only beans carrying one of these (fully qualified) annotations are timed. |
| `database.enabled` | `true` | Database server statistics (needs a single `DataSource` candidate). |
| `database.poll-interval` | `15s` | How often the gauges are refreshed. |
| `database.top-statements` | `10` | Statements listed in the evidence. |
| `database.max-statement-length` | `300` | Statement text is truncated to this length. |
| `session-memory.enabled` | `false` | Per-session memory estimation. |
| `session-memory.interval` / `sample-size` | `60s` / `5` | Sessions measured per interval. |
| `session-memory.lock-timeout` | `50ms` | A session busy for longer is skipped (`result=busy`), never blocked. |
| `session-memory.max-session-size` | `64MB` | Measurement stops above this (`result=too_large`). |
| `session-memory.component-counts-enabled` | `false` | Also count server-side component instances in the sampled UIs. Requires session-memory sampling. |
| `session-memory.excluded-class-prefixes` | Spring context/bean factory/AOP, `Thread`, `ClassLoader`, Hikari | Objects not counted as session state. |
| `evidence.enabled` | `true` | The `loadtestevidence` endpoint. |

## Per-session memory: what the numbers mean

Both values are **estimates**, labelled as such in the evidence:

1. **Serialized size** (`vaadin.session.memory.serialized`): every `interval`, up to `sample-size` random
   live sessions are locked with `tryLock(lock-timeout)` and their UIs (component trees, session-scoped
   state) are Java-serialized into a counting stream. Spring singletons, the application context,
   non-`Serializable` objects and the excluded class prefixes are cut out and counted
   (`excludedObjectsPerSample`), so shared state is not attributed to each session. Serialized bytes are
   typically smaller than heap bytes (no object headers/padding), so treat this as a lower bound and a
   trend indicator.
2. **Heap estimate** (`vaadin.session.memory.heap.estimate`) = (last post-GC heap − idle post-GC heap) /
   active sessions. The idle baseline is the smallest post-GC heap seen with zero sessions. It includes
   caches and anything else that grows with load, so treat it as an upper bound. It is only meaningful
   once a GC has run under load.

Use them together: the true per-session cost is usually between the two. Sampling costs one
serialization per sampled session per interval and takes the session lock briefly; keep it off for
pure throughput benchmarks if that matters. A push-connected-UI gauge was considered and dropped:
reading push state requires the session lock from a non-request thread.

When `session-memory.component-counts-enabled=true`, the same locked sample walks each sampled UI's component
children and records the count and largest count seen since startup. This adds a second tree walk and is disabled by
default. It is a component-instance proxy, not Flow's internal state-tree node count, a heap size, or a stale-view
leak detector; use it to compare the size of representative server-side views, not to infer exact retained bytes.

## UI and HTTP session expiration

The sample app exposes Vaadin's standard settings without changing their defaults:

```properties
vaadin.heartbeat-interval=${CRM_VAADIN_HEARTBEAT_INTERVAL:300}
vaadin.close-idle-sessions=${CRM_VAADIN_CLOSE_IDLE_SESSIONS:false}
```

An open UI sends heartbeats; three missed consecutive heartbeats expire that UI. An HTTP session with an open,
heartbeating UI can remain alive indefinitely unless `vaadin.close-idle-sessions=true`. With that setting enabled,
the servlet session timeout is measured from the last non-heartbeat request and can log out a user who returns to an
idle tab. Closing the last browser tab is not itself proof that server state was immediately collected: cleanup of
closed UIs is checked on later requests to the same session, and the HTTP session timeout remains the fallback.

`VaadinUiExpirationIT` verifies both sides against the sample's `expiration-test` profile (2-second heartbeat,
20-second servlet timeout, close-idle-sessions enabled): heartbeats keep an idle page usable beyond three intervals,
then server-side evidence confirms that the idle session is destroyed. The test is opt-in because it requires a
running sample app and can take up to about 70 seconds, including the servlet container's asynchronous expiration sweep.

Run it on Windows from `load-test` after packaging the sample app. In one PowerShell window:

```powershell
$env:CRM_TEST_PASSWORD = '<same test password used by the test runner>'
java -jar samples/crm-app/target/sample-crm-app-0.1.0-SNAPSHOT.jar --spring.profiles.active=embedded-pg,expiration-test --crm.embedded-pg.port=0 --crm.embedded-pg.data-dir=target\pgdata-expiration-test
```

In another PowerShell window:

```powershell
$env:CRM_TEST_PASSWORD = '<same test password used by the app>'
mvn -pl samples/crm-app -Dit.test=VaadinUiExpirationIT -DskipScenarios=false -Dloadtest.baseUrl=http://localhost:18080 -Dloadtest.managementUrl=http://localhost:18082 verify
```

## Database monitoring

`DatabaseMonitor` is an SPI: `DatabaseMonitorProvider.supports(productName)` and `create(dataSource)`.
PostgreSQL is built in (`pg_stat_activity`, `pg_stat_database`, `pg_stat_statements`). Other databases
(MySQL `performance_schema`, SQL Server DMVs) can be added by registering a `DatabaseMonitorProvider`
bean; unsupported databases simply get no `database` section and no `db.server.*` meters.

Top statements need the `pg_stat_statements` extension:
`shared_preload_libraries=pg_stat_statements` on the server and `CREATE EXTENSION pg_stat_statements`
in the application database. The compose `app-db` and the sample's `embedded-pg` profile do both.
Without it the evidence reports `statementsAvailable: false` with the reason. A non-superuser sees full
text only for its own statements (others need `pg_read_all_stats`). Monitor queries bypass the JDBC
timer so they do not pollute `jdbc.statement`.

## Tracing (OpenTelemetry)

The sample application adds `spring-boot-starter-opentelemetry` and configures (Boot 4.1 names):

```properties
management.otlp.metrics.export.enabled=false            # metrics are scraped by Prometheus
management.tracing.sampling.probability=${CRM_TRACING_SAMPLING:0.1}
management.tracing.export.enabled=${CRM_TRACING_EXPORT:false}
management.opentelemetry.tracing.export.otlp.endpoint=${CRM_OTLP_TRACES_ENDPOINT:http://localhost:4318/v1/traces}
management.logging.export.otlp.enabled=false
```

Locally export is off. Under docker compose the app sends spans to `otel-collector:4318`, whose traces
pipeline currently ends in the `debug` exporter: the fixed stack has no trace store. To keep traces,
add an exporter for a backend (e.g. Grafana Tempo or Jaeger) to `docker/otel-collector/config.yaml`.
Keep sampling low at 10,000 users; spans per Vaadin request include every JDBC statement.

## Overhead

Per Vaadin request, service call and JDBC statement: one `Observation` (a timer update; plus a span when
tracing samples it). The JDBC wrapper adds JDK dynamic proxies on `Connection` and `Statement`. The
database poller runs one query every `poll-interval` on a pooled connection (the top-statements query
runs only for evidence). These overheads have not been benchmarked separately; compare a run with
`loadtest.instrumentation.enabled=false` if exact numbers matter.

This starter remains independent of Vaadin's commercial Observability Kit and does not upgrade the platform's
Vaadin version. It supplies open-stack equivalents for the load-test signals it needs (Micrometer timers, session/UI
lifecycle, browser-side metrics from the existing workers, and sampled session/component state). Applications can
still use the Kit separately if they have a license, but should avoid enabling two owners for the same meters.

## Verified (local e2e, embedded PostgreSQL)

`scripts\e2e-local.ps1 -Vus 10 -Duration 1m -BrowserUsers 2` against the sample app: run `passed`;
Prometheus exposed `vaadin_request_seconds` (init 201, uidl 1,082, other 203), `jdbc_statement_seconds`
(select 540, insert 68, update 67, ddl 5), `service_method_seconds` for `CustomerService` and
`CustomerRepository`, 14 `db_server_*` series and `vaadin_session_memory_*`. The evidence showed 67 audited
saves, `pg_stat_statements` top statements, 10 measured session samples (mean 42,188 serialized bytes,
max 91,842) and a heap estimate of about 234 KB per session at 67 active sessions. These are small-scale
functional numbers, not capacity results.
