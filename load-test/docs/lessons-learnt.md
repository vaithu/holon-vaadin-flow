# Lessons learnt from the `demo` capacity runs

Findings from load-testing the `demo` module (Vaadin 25.3, Spring Boot 4.1, JDK 25, Postgres 16, k6) at 10 to 5,000
users. Most were mistakes in the test, not in the application. Read this before the next run.

## Checklist before a run

1. **One session and one UI per virtual user.** The generated scripts treat each iteration as a new browser session
   (k6 resets cookies per iteration), which is right for login → work → logout journeys. For a *held-user* capacity
   test (N users connected at once) it creates a session and UI per iteration, so memory and session counts
   multiply. Use a script that initialises the UI once per VU and loops over actions, with `noCookiesReset: true`.
   The reference is `demo/src/test/resources/loadtest/k6/vaadin.js`.
2. **Send heartbeats.** The server closes a UI after 3 missed heartbeat intervals, and UIDL requests do not count.
   If the app sets `vaadin.heartbeat-interval=120`, a silent k6 user is dropped after 360 s and the run
   under-reports load and memory (our first 5K run showed 1,830 UIs for 5,000 sessions). `VaadinSession.think()`
   now sends a heartbeat per interval and reads the interval from the init response (override with
   `HEARTBEAT_INTERVAL`, seconds).
3. **Check that users are alive, not only that requests succeeded.** A response with `meta.resynchronize` or
   `sessionExpired` is HTTP 200. The runtime now counts both as an application error. Also compare
   `live UIs`, `live sessions`, and heartbeat request counts with the user count at two points of the hold
   (`early UIs` vs the end): they must match within a few percent, and sessions must not exceed users × 1.5.
4. **Distinguish UI expiry from HTTP session expiry.** An open UI's heartbeat keeps both the UI and HTTP session
   alive by default. `vaadin.close-idle-sessions=true` changes that: the servlet timeout ignores heartbeats and can
   log out a user who returns to an idle tab. Closing every browser tab does not guarantee immediate cleanup; closed-UI
   detection needs another request in that session, with HTTP session timeout as the fallback. The sample's
   `expiration-test` profile and `VaadinUiExpirationIT` exercise this distinction with short intervals.
5. **Warm up.** A few passes of every screen before measuring. Page-load p95 at 100 users dropped from 2–3.6 s to
   70–165 ms once the JIT and caches were warm.
6. **Vary the data.** Random search terms and rows, or the database serves everything from one cached plan and one
   hot page.
7. **Restart the application before every run.** Heap, caches and sessions from the previous run contaminate the
   next one (several early "OOM" results were this).
8. **Realistic think time.** The templates use 1 s and 3 s. A real CRM user acts every 30–60 s. 5 s think time was
   6–10× harsher than real use and made 5K users look broken. State the think time next to every result.
9. **Keep the host quiet.** Other containers on the Docker host (another compose stack, ollama) moved p95 by 3–5×
   between identical 1,000-user runs. Check `docker ps` first, and repeat each row at least twice and report the
   median and the range.

## What the data showed

| Finding | Evidence |
|---|---|
| Memory per session is about 0.4–0.5 MB on top of a baseline of about 65–85 MB | Live heap 2.0–2.4 GB for 5,000 sessions |
| The client-rendered side menu and lazy grids cost no server nodes | Heap histogram; the first claim that they did was wrong |
| 5,000 users at a 30 s think time on 8 CPU / 8 GB: p95 page load 68–120 ms, about 340 req/s, 0% failures | Valid only with heartbeats |
| The database was the bottleneck only for Invoices, because the list loaded rows to total them per status | Fixed with a grouped, cached summary and two indexes; p95 16.8 s → under 100 ms |
| Pool size 50 was enough at 1,000 users; peak use was 18–50 connections | Hikari |

## Scaling to 100K users (extrapolation, not measured)

- About 45–50 GB of live heap and about 7,000 req/s at a 30 s think time: roughly 20–25 nodes of 4–8 CPU / 8–16 GB
  behind a sticky load balancer (no session serialisation needed unless you want failover).
- A connection pooler (RDS Proxy or PgBouncer) in front of Postgres; do not give every node a 50-connection pool.
- One machine cannot generate 100K users: distribute k6 over the workers of this platform
  ([k6-worker.md](k6-worker.md)).

## Still missing in the harness

- App CPU, GC pause and Hikari "pending" columns, to tell CPU-bound from DB-bound at a glance.
- A baseline-subtracted memory per session in the report.
- Thresholds configurable per run.
