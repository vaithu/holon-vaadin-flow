# Workload profile templates

Each file is a request body for `POST /api/v1/profiles`, sized for the 10,000-user target. They are
validated by `ProfileTemplatesTest` (control-plane), so every file stays loadable. Copy and edit them for
your application; `scripts/validate-capacity.ps1` generates the same shapes at smaller sizes for local
validation.

| File | Kind | Shape | What to look at |
|---|---|---|---|
| `load-10000.json` | load | ramp 20 min, hold 30 min | The final progressive stage. Copy with a smaller target for the 100 / 500 / 1,000 / 2,500 / 5,000 stages. Ramp slowly enough that logins do not dominate. |
| `stress-15000.json` | stress | +2,500 users every 15 min up to 15,000 | The breaking point: the first step where thresholds or section 15 checks fail. Each step holds for 10 min so a failure can be attributed to one level. |
| `spike-10000.json` | spike | 1,000 → 10,000 in 1 min → 1,000 | Recovery: after the drop, latency and errors should return to the baseline and active sessions should drain. |
| `soak-5000-8h.json` | soak | 5,000 users for 8 h | Slow growth a short run hides: post-GC heap, retained sessions, DB connections, temp bytes and creeping latency. |
| `noisy-neighbour-10000.json` | custom | 70% of the users in one tenant | Replace the tenant keys with your own. Run it after a balanced run at the same level and compare per-tenant p95. The quiet tenants should not degrade beyond the comparison tolerance. |

The capacity report (`GET /api/v1/capacity-report`) places runs of kind smoke, load and custom on the
progressive stages. Stress, spike and soak runs are reported as separate workloads. Leave noisy-neighbour
runs out of the report's run list, because their skewed distribution makes them unsuitable as a stage
result.

Think time (1 s between actions, 3 s between pages) is a starting point. Measure real users and set
`thinkTime` from what you observe, because the number of concurrent users a server can sustain depends
directly on it. In the demo runs, 5 s was 6–10× harsher than real users, who act every 30–60 s; use
`actionMs` of 30000 for a held-user capacity test, and keep 1–3 s only for stress. See
[../docs/lessons-learnt.md](../docs/lessons-learnt.md).
