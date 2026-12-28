-- Platform PostgreSQL schema, version 1 (spec §7). Applied by Flyway into schema "platform".
-- Holds only load-testing platform data; application-under-test tables never live here.
-- Credentials are stored as references to a secret store, never as values (spec §13).

CREATE TABLE application (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    app_key             VARCHAR(64)  NOT NULL UNIQUE CHECK (app_key ~ '^[a-z][a-z0-9-]*$'),
    name                VARCHAR(200) NOT NULL,
    description         TEXT,
    vaadin_version      VARCHAR(32),
    spring_boot_version VARCHAR(32),
    java_version        VARCHAR(32),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE environment (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id    UUID         NOT NULL REFERENCES application (id) ON DELETE CASCADE,
    env_key           VARCHAR(64)  NOT NULL CHECK (env_key ~ '^[a-z][a-z0-9-]*$'),
    name              VARCHAR(200) NOT NULL,
    kind              VARCHAR(16)  NOT NULL CHECK (kind IN ('local', 'test', 'staging', 'production')),
    base_url          VARCHAR(500) NOT NULL,
    evidence_url      VARCHAR(500),
    metrics_url       VARCHAR(500),
    -- Safe default: write scenarios are refused unless explicitly allowed, and never against production.
    allow_destructive BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (application_id, env_key),
    CONSTRAINT environment_no_destructive_production CHECK (NOT (kind = 'production' AND allow_destructive))
);

-- A secret reference such as 'docker-secret:crm_test_password' or 'env:CRM_TEST_PASSWORD'.
CREATE TABLE environment_credential (
    environment_id UUID        NOT NULL REFERENCES environment (id) ON DELETE CASCADE,
    purpose        VARCHAR(32) NOT NULL CHECK (purpose IN ('test-users', 'app-db-monitoring', 'app-db-diagnostic')),
    username       VARCHAR(200),
    secret_ref     VARCHAR(300) NOT NULL
        CHECK (secret_ref ~ '^(docker-secret|env|file|vault):[A-Za-z0-9_./-]+$'),
    PRIMARY KEY (environment_id, purpose)
);

CREATE TABLE tenant (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    environment_id UUID         NOT NULL REFERENCES environment (id) ON DELETE CASCADE,
    tenant_key     VARCHAR(64)  NOT NULL,
    name           VARCHAR(200) NOT NULL,
    user_count     INTEGER      NOT NULL DEFAULT 0 CHECK (user_count >= 0),
    UNIQUE (environment_id, tenant_key)
);

CREATE TABLE scenario (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID         NOT NULL REFERENCES application (id) ON DELETE CASCADE,
    scenario_key   VARCHAR(64)  NOT NULL CHECK (scenario_key ~ '^[a-z][a-z0-9-]*$'),
    name           VARCHAR(200) NOT NULL,
    description    TEXT,
    -- Scenarios that modify data are only runnable against environments with allow_destructive.
    modifies_data  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (application_id, scenario_key)
);

-- Immutable once created, so historical runs stay reproducible and comparable.
CREATE TABLE scenario_version (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    scenario_id       UUID        NOT NULL REFERENCES scenario (id) ON DELETE CASCADE,
    version           INTEGER     NOT NULL CHECK (version > 0),
    -- Version of the JSON definition format, for backward-compatible readers.
    format_version    INTEGER     NOT NULL DEFAULT 1 CHECK (format_version > 0),
    definition        JSONB       NOT NULL,
    converter_id      VARCHAR(64),
    converter_version VARCHAR(32),
    har_sha256        CHAR(64),
    script_sha256     CHAR(64),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by        VARCHAR(200),
    UNIQUE (scenario_id, version)
);

CREATE TABLE workload_profile (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    profile_key    VARCHAR(64)  NOT NULL UNIQUE CHECK (profile_key ~ '^[a-z][a-z0-9-]*$'),
    name           VARCHAR(200) NOT NULL,
    kind           VARCHAR(16)  NOT NULL CHECK (kind IN ('smoke', 'load', 'stress', 'spike', 'soak', 'custom')),
    format_version INTEGER      NOT NULL DEFAULT 1 CHECK (format_version > 0),
    -- Stages, VUs or arrival rates, think time, tenant distribution, scenario weights.
    definition     JSONB        NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE worker (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name              VARCHAR(200) NOT NULL UNIQUE,
    kind              VARCHAR(16)  NOT NULL CHECK (kind IN ('k6', 'playwright')),
    host              VARCHAR(200) NOT NULL,
    tool_version      VARCHAR(32),
    max_vus           INTEGER CHECK (max_vus > 0),
    labels            JSONB        NOT NULL DEFAULT '{}'::jsonb,
    status            VARCHAR(16)  NOT NULL DEFAULT 'offline'
        CHECK (status IN ('online', 'busy', 'offline', 'unhealthy')),
    registered_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_heartbeat_at TIMESTAMPTZ
);

CREATE TABLE test_run (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    run_number          BIGINT GENERATED ALWAYS AS IDENTITY UNIQUE,
    environment_id      UUID        NOT NULL REFERENCES environment (id),
    workload_profile_id UUID REFERENCES workload_profile (id),
    label               VARCHAR(200),
    -- Fully resolved configuration snapshot, so later profile edits never change history.
    configuration       JSONB       NOT NULL,
    status              VARCHAR(16) NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'running', 'passed', 'failed', 'aborted', 'error')),
    requested_by        VARCHAR(200),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    started_at          TIMESTAMPTZ,
    finished_at         TIMESTAMPTZ,
    CONSTRAINT test_run_time_order CHECK (finished_at IS NULL OR started_at IS NULL OR finished_at >= started_at)
);
CREATE INDEX test_run_environment_created_idx ON test_run (environment_id, created_at DESC);

CREATE TABLE test_run_scenario (
    test_run_id         UUID    NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    scenario_version_id UUID    NOT NULL REFERENCES scenario_version (id),
    weight              INTEGER NOT NULL DEFAULT 1 CHECK (weight > 0),
    PRIMARY KEY (test_run_id, scenario_version_id)
);

CREATE TABLE test_run_worker (
    test_run_id   UUID        NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    worker_id     UUID        NOT NULL REFERENCES worker (id),
    assigned_vus  INTEGER     NOT NULL CHECK (assigned_vus >= 0),
    status        VARCHAR(16) NOT NULL DEFAULT 'assigned'
        CHECK (status IN ('assigned', 'running', 'finished', 'failed')),
    -- Load generator health: peak CPU, memory, network, dropped iterations.
    health        JSONB       NOT NULL DEFAULT '{}'::jsonb,
    started_at    TIMESTAMPTZ,
    finished_at   TIMESTAMPTZ,
    PRIMARY KEY (test_run_id, worker_id)
);

-- Metrics metadata: what each stored metric means and how to compare it across runs.
CREATE TABLE metric_definition (
    metric_key       VARCHAR(100) PRIMARY KEY,
    source           VARCHAR(16)  NOT NULL CHECK (source IN ('k6', 'browser', 'app', 'vaadin', 'jvm', 'postgres', 'infra')),
    kind             VARCHAR(16)  NOT NULL CHECK (kind IN ('trend', 'rate', 'counter', 'gauge')),
    unit             VARCHAR(16)  NOT NULL,
    higher_is_better BOOLEAN      NOT NULL,
    description      TEXT         NOT NULL
);

CREATE TABLE run_metric (
    test_run_id UUID             NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    metric_key  VARCHAR(100)     NOT NULL REFERENCES metric_definition (metric_key),
    -- 'run' for whole-run values, otherwise e.g. 'step:19 uidl click', 'tenant:acme', 'worker:k6-1'.
    scope       VARCHAR(200)     NOT NULL DEFAULT 'run',
    stat        VARCHAR(8)       NOT NULL
        CHECK (stat IN ('avg', 'min', 'med', 'p90', 'p95', 'p99', 'max', 'count', 'rate', 'value', 'delta')),
    value       DOUBLE PRECISION NOT NULL,
    PRIMARY KEY (test_run_id, metric_key, scope, stat)
);

-- Server-side evidence snapshots (e.g. the sample app's /actuator/loadtestevidence) before and after a run.
CREATE TABLE run_evidence (
    test_run_id UUID        NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    phase       VARCHAR(8)  NOT NULL CHECK (phase IN ('before', 'after')),
    captured_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    payload     JSONB       NOT NULL,
    PRIMARY KEY (test_run_id, phase)
);

CREATE TABLE run_comparison (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    baseline_run_id  UUID        NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    candidate_run_id UUID        NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    result           JSONB       NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (baseline_run_id, candidate_run_id),
    CONSTRAINT run_comparison_distinct_runs CHECK (baseline_run_id <> candidate_run_id)
);

CREATE TABLE report (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    test_run_id  UUID         NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    format       VARCHAR(8)   NOT NULL CHECK (format IN ('html', 'json')),
    storage_uri  VARCHAR(500) NOT NULL,
    sha256       CHAR(64)     NOT NULL,
    size_bytes   BIGINT       NOT NULL CHECK (size_bytes >= 0),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (test_run_id, format)
);

-- Scenario versions are append-only.
CREATE FUNCTION forbid_scenario_version_update() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'scenario_version % is immutable; create a new version instead', OLD.id;
END;
$$;

CREATE TRIGGER scenario_version_immutable
    BEFORE UPDATE ON scenario_version
    FOR EACH ROW EXECUTE FUNCTION forbid_scenario_version_update();
