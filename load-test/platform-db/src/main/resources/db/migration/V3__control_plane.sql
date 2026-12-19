-- Control plane (Phase 3) additions. Never edit an applied migration; add a new version instead.

-- Why a run ended in its current state, e.g. 'aborted by admin' or a worker failure.
ALTER TABLE test_run ADD COLUMN status_reason TEXT;
CREATE INDEX test_run_active_idx ON test_run (status) WHERE status IN ('pending', 'running');

-- Payload of the worker's latest heartbeat (CPU, memory, network, dropped iterations).
ALTER TABLE worker ADD COLUMN last_health JSONB;

-- Built-in profiles are read-only templates; copy one to customise it.
ALTER TABLE workload_profile ADD COLUMN builtin BOOLEAN NOT NULL DEFAULT FALSE;

INSERT INTO workload_profile (profile_key, name, kind, builtin, definition) VALUES
    ('smoke', 'Smoke: 2 VUs for 1 minute', 'smoke', TRUE,
     '{"executor": "constant-vus", "vus": 2, "duration": "1m",
       "thinkTime": {"actionMs": 1500, "pageMs": 3000},
       "thresholds": {"http_req_failed": ["rate<0.01"], "checks": ["rate>0.99"]}}'),
    ('load-50', 'Load: ramp to 50 VUs, hold 5 minutes', 'load', TRUE,
     '{"executor": "ramping-vus", "startVUs": 0, "gracefulRampDown": "30s",
       "stages": [{"duration": "1m", "target": 50}, {"duration": "5m", "target": 50}, {"duration": "1m", "target": 0}],
       "thinkTime": {"actionMs": 1500, "pageMs": 3000},
       "thresholds": {"http_req_failed": ["rate<0.01"], "http_req_duration": ["p(95)<1000"]}}'),
    ('stress-1000', 'Stress: steps of 100, 250, 500 and 1,000 VUs', 'stress', TRUE,
     '{"executor": "ramping-vus", "startVUs": 0, "gracefulRampDown": "1m",
       "stages": [{"duration": "2m", "target": 100}, {"duration": "3m", "target": 100},
                  {"duration": "2m", "target": 250}, {"duration": "3m", "target": 250},
                  {"duration": "2m", "target": 500}, {"duration": "3m", "target": 500},
                  {"duration": "2m", "target": 1000}, {"duration": "3m", "target": 1000},
                  {"duration": "2m", "target": 0}],
       "thinkTime": {"actionMs": 1500, "pageMs": 3000}}'),
    ('spike-500', 'Spike: 50 VUs, jump to 500 for 2 minutes', 'spike', TRUE,
     '{"executor": "ramping-vus", "startVUs": 0, "gracefulRampDown": "30s",
       "stages": [{"duration": "1m", "target": 50}, {"duration": "2m", "target": 50},
                  {"duration": "30s", "target": 500}, {"duration": "2m", "target": 500},
                  {"duration": "30s", "target": 50}, {"duration": "3m", "target": 50},
                  {"duration": "1m", "target": 0}],
       "thinkTime": {"actionMs": 1500, "pageMs": 3000}}'),
    ('soak-100', 'Soak: 100 VUs for 2 hours', 'soak', TRUE,
     '{"executor": "ramping-vus", "startVUs": 0, "gracefulRampDown": "1m",
       "stages": [{"duration": "5m", "target": 100}, {"duration": "2h", "target": 100}, {"duration": "5m", "target": 0}],
       "thinkTime": {"actionMs": 1500, "pageMs": 3000}, "maxSessionDuration": "30m"}');
