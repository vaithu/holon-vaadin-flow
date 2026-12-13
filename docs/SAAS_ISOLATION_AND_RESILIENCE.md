# SaaS isolation: why one user's hang affects everyone, and what to add

Status: backlog / reference. Nothing here is implemented yet unless noted.

## Why one user can hang the whole app

Vaadin Flow keeps UI state per user, but the resources behind it are shared by all users in the JVM.

1. **Servlet thread pool is finite.** Every UI event holds a request thread (Tomcat default about 200). Slow DB calls, external APIs or locks pile up threads until nobody can be served.
2. **Session lock is per user.** `VaadinSession` is locked per request, so it only queues that user's own requests. The spread comes from the shared pools below.
3. **DB connection pool exhaustion.** A few long queries (unbounded fetch, missing index) hold all Hikari connections (default 10).
4. **Heavy work on the request thread.** Big exports, reports and load-all-rows block the thread and allocate a lot of memory.
5. **Memory and GC pressure.** One huge session can cause long GC pauses that freeze the whole JVM.
6. **Shared locks and singletons.** `synchronized` blocks, shared caches and slow singleton beans serialize all users.
7. **Push/websocket connections** hold extra threads and memory.

## Diagnose first

Take a thread dump during a hang (`jcmd <pid> Thread.print` or `jstack`). Look for threads blocked on the DB, a lock or HTTP, and check whether the Hikari pool is at max active. See also `OBSERVABILITY_PATTERNS.md`, `VAADIN_PERFORMANCE_PITFALLS.md` and `SCALABILITY_ANALYSIS_10K_USERS.md`.

## Framework guardrails to add (`iyen-core`)

Priority order:

1. **Hard page-size cap** in `EntityListBuilder.DataSource` and `EntityService`. Clamp `limit` (e.g. 200) and reject unbounded fetches.
2. **Default query timeout** in `EntityService`. Apply a statement timeout to every Datastore call and show a friendly notification on timeout.
3. **Async helper**, e.g. `UIUtils.runAsync(ui, task, onResult)`, on a bounded executor. Wraps `ui.access` and handles errors. Use it for exports and reports.
4. **Slow-request watchdog.** A `VaadinServiceInitListener` that logs and meters requests over N seconds, including a thread dump of the offender.
5. **Bulkhead executors.** Separate bounded pools for exports, reports and AI calls. Reject or queue when full and show "busy, try again".
6. **Per-tenant/user throttle.** Rate limit plus a concurrent-request cap (Bucket4j or Resilience4j).
7. **Export row limit.** Stream in chunks, set a maximum, run async.
8. **Safe config defaults** in the demo: Hikari `connectionTimeout` and `maximumPoolSize`, Tomcat `threads.max`, session timeout, Micrometer pool and thread metrics.

## Operational measures

- Timeouts on every external call (DB, HTTP, `server.tomcat.connection-timeout`).
- Circuit breakers (Resilience4j) around external services.
- Separate, smaller DB pool for reporting.
- Keep UI and session state small. Set `-Xmx` and a sane GC (G1 or ZGC).
- Run multiple instances behind a load balancer with sticky sessions, health checks and auto-restart, so a hung node only affects a subset of users.
- Virtual threads: see `VIRTUAL_THREADS_CONFIG.properties`. They remove thread-pool starvation but not DB pool or memory limits.
