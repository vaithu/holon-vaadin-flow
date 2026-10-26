-- Tables owned by holon-workflow-engine (PostgreSQL).
-- NOT picked up automatically: copy into your app's Flyway folder under your next version number,
-- e.g. V12__holon_workflow_tables.sql. Your own document table (e.g. orders) is separate; see README.

CREATE TABLE wf_definition (
    id                 VARCHAR(64)  PRIMARY KEY,
    tenant_id          VARCHAR(64)  NOT NULL,
    document_type      VARCHAR(100) NOT NULL,
    -- v1.4: monotonically increasing per (tenant, type). New rows get the
    -- next version on publish. Documents pin themselves to a specific
    -- version at submit time, so a republish does not affect in-flight
    -- documents.
    definition_version BIGINT       NOT NULL DEFAULT 1,
    approval_required  BOOLEAN      NOT NULL,
    -- v1.2+: ordered list of stages; null for legacy rows that only carry rules_json.
    stages_json        TEXT,
    -- v1.1 legacy: flat list of rules (no stages). Nullable in v1.2+; new rows write to stages_json.
    rules_json         TEXT,
    -- JPA optimistic-lock counter; distinct from definition_version.
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_wf_definition_tenant_type_version UNIQUE (tenant_id, document_type, definition_version)
);
CREATE INDEX ix_wf_definition_tenant_type ON wf_definition (tenant_id, document_type);

CREATE TABLE wf_approval_task (
    id                  VARCHAR(64)   PRIMARY KEY,
    tenant_id           VARCHAR(64)   NOT NULL,
    document_id         VARCHAR(64)   NOT NULL,
    creator_user_id     VARCHAR(200),
    rule_name           VARCHAR(200),
    assigned_to         VARCHAR(200),
    assigned_role       VARCHAR(200),
    assigned_department VARCHAR(200),
    status              VARCHAR(20)   NOT NULL,
    created_at          TIMESTAMP     NOT NULL,
    due_at              TIMESTAMP,
    escalate_to_role    VARCHAR(200),
    resolved_at         TIMESTAMP,
    resolved_by         VARCHAR(200),
    comment_text        VARCHAR(2000),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_wf_task_status   CHECK (status IN ('PENDING','APPROVED','REJECTED','ESCALATED','CANCELLED')),
    CONSTRAINT ck_wf_task_assignee CHECK (assigned_to IS NOT NULL OR assigned_role IS NOT NULL
                                          OR assigned_department IS NOT NULL)
);
CREATE INDEX ix_wf_task_document ON wf_approval_task (tenant_id, document_id);
CREATE INDEX ix_wf_task_user     ON wf_approval_task (tenant_id, status, assigned_to);
CREATE INDEX ix_wf_task_role     ON wf_approval_task (tenant_id, status, assigned_role);
CREATE INDEX ix_wf_task_dept     ON wf_approval_task (tenant_id, status, assigned_department);
CREATE INDEX ix_wf_task_due      ON wf_approval_task (tenant_id, status, due_at);
-- Helps getApprovalTasks filter self-approval in one query, without a join.
CREATE INDEX ix_wf_task_creator  ON wf_approval_task (tenant_id, creator_user_id);

CREATE TABLE wf_transition (
    seq            BIGSERIAL     PRIMARY KEY,
    transition_id  VARCHAR(64)   NOT NULL,
    tenant_id      VARCHAR(64)   NOT NULL,
    document_id    VARCHAR(64)   NOT NULL,
    previous_state VARCHAR(30)   NOT NULL,
    new_state      VARCHAR(30)   NOT NULL,
    action         VARCHAR(30)   NOT NULL,
    performed_by   VARCHAR(200)  NOT NULL,
    comment_text   VARCHAR(2000),
    performed_at   TIMESTAMP     NOT NULL,
    -- v1.3: timeline category. Nullable for back-compat with rows written before v1.3.
    category       VARCHAR(30),
    task_id        VARCHAR(64),
    from_stage     VARCHAR(100),
    to_stage       VARCHAR(100)
);
CREATE INDEX ix_wf_transition_document ON wf_transition (tenant_id, document_id, seq);
CREATE INDEX ix_wf_transition_category ON wf_transition (tenant_id, category);

-- v1.4: idempotency keys. The (tenant_id, idempotency_key) UNIQUE
-- constraint is what gives multi-process "first writer wins" semantics:
-- a concurrent caller with the same key will fail to insert, and the
-- engine treats the second call as a duplicate.
CREATE TABLE wf_idempotency (
    id              BIGSERIAL     PRIMARY KEY,
    tenant_id       VARCHAR(64)   NOT NULL,
    idempotency_key VARCHAR(200)  NOT NULL,
    document_id     VARCHAR(64)   NOT NULL,
    action          VARCHAR(30)   NOT NULL,
    resulting_state VARCHAR(30)   NOT NULL,
    recorded_at     TIMESTAMP     NOT NULL,
    CONSTRAINT uq_wf_idempotency_tenant_key UNIQUE (tenant_id, idempotency_key)
);
CREATE INDEX ix_wf_idempotency_recorded_at ON wf_idempotency (recorded_at);
