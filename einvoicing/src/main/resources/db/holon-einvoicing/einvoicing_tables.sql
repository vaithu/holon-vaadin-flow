-- Tables owned by holon-einvoicing-engine (PostgreSQL).
-- NOT picked up automatically: copy into your app's Flyway folder under your next version number,
-- e.g. V12__holon_einvoicing_tables.sql. Your own invoice table is separate; this module only
-- ever consumes an in-memory InvoiceReference snapshot of it (see README).

-- One row per published version of a CompliancePolicy. New rows get the
-- next version on publish for the (tenant, jurisdiction, kind) triple. A
-- compliance/transport document pins itself to a specific version at first
-- submission, so a later republish never affects it. Never updated or
-- deleted.
CREATE TABLE einv_compliance_policy (
    id                VARCHAR(64)  PRIMARY KEY,
    tenant_id         VARCHAR(64)  NOT NULL,
    jurisdiction_code VARCHAR(20)  NOT NULL,
    document_kind     VARCHAR(20)  NOT NULL,
    policy_version    BIGINT       NOT NULL DEFAULT 1,
    required          BOOLEAN      NOT NULL,
    -- Opaque, jurisdiction-defined rules payload (e.g. JSON); only the matching
    -- JurisdictionProfile interprets it, this module never parses it.
    rules_config      TEXT,
    CONSTRAINT ck_einv_policy_kind CHECK (document_kind IN ('INVOICE_COMPLIANCE','TRANSPORT')),
    CONSTRAINT uq_einv_policy_tenant_jur_kind_version
        UNIQUE (tenant_id, jurisdiction_code, document_kind, policy_version)
);
CREATE INDEX ix_einv_policy_tenant_jur_kind
    ON einv_compliance_policy (tenant_id, jurisdiction_code, document_kind);

-- Tracks the compliance lifecycle (registration / clearance / reporting) of
-- one business invoice in one jurisdiction. Linked to the canonical invoice
-- only by invoice_id -- a loose, by-id reference, never a foreign key --
-- so this module stays independent of whatever entity the app uses for
-- invoices. transport_document_ids is an optional, comma-separated list of
-- links to einv_transport_document rows; it is never required to be set.
CREATE TABLE einv_compliance_record (
    id                     VARCHAR(64)  PRIMARY KEY,
    tenant_id              VARCHAR(64)  NOT NULL,
    invoice_id             VARCHAR(64)  NOT NULL,
    jurisdiction_code      VARCHAR(20)  NOT NULL,
    policy_version         BIGINT,
    status                 VARCHAR(20)  NOT NULL,
    external_reference     VARCHAR(200),
    created_at             TIMESTAMP,
    updated_at             TIMESTAMP,
    transport_document_ids TEXT,
    -- Append-only audit trail of status transitions; see StatusHistoryCodec.
    status_history         TEXT,
    version                BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_einv_compliance_status
        CHECK (status IN ('NOT_REQUIRED','PENDING','SUBMITTED','ACCEPTED','REJECTED','FAILED','CANCELLED'))
);
CREATE INDEX ix_einv_compliance_tenant_invoice ON einv_compliance_record (tenant_id, invoice_id);
CREATE INDEX ix_einv_compliance_tenant_status  ON einv_compliance_record (tenant_id, status);

-- Tracks the compliance lifecycle of one goods-movement / consignment
-- document (e.g. a transport note, waybill or delivery document) in one
-- jurisdiction. Lives entirely independently of any invoice: invoice_ids is
-- an optional, comma-separated list of linked invoices, possibly empty.
CREATE TABLE einv_transport_document (
    id                 VARCHAR(64)  PRIMARY KEY,
    tenant_id          VARCHAR(64)  NOT NULL,
    jurisdiction_code  VARCHAR(20)  NOT NULL,
    policy_version     BIGINT,
    status             VARCHAR(20)  NOT NULL,
    external_reference VARCHAR(200),
    created_at         TIMESTAMP,
    updated_at         TIMESTAMP,
    invoice_ids        TEXT,
    status_history     TEXT,
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_einv_transport_status
        CHECK (status IN ('NOT_REQUIRED','PENDING','SUBMITTED','ACCEPTED','REJECTED','FAILED','CANCELLED'))
);
CREATE INDEX ix_einv_transport_tenant_status ON einv_transport_document (tenant_id, status);

-- One row per submission attempt against a jurisdiction, for either an
-- einv_compliance_record or an einv_transport_document (see owner_kind /
-- owner_id). Preserves the request payload, response payload, external
-- reference, timestamps and outcome in full for auditability; never
-- updated once written -- each retry is its own row.
CREATE TABLE einv_submission_record (
    id                  VARCHAR(64)  PRIMARY KEY,
    tenant_id           VARCHAR(64)  NOT NULL,
    owner_kind          VARCHAR(20)  NOT NULL,
    owner_id            VARCHAR(64)  NOT NULL,
    idempotency_key     VARCHAR(200),
    attempt             INTEGER      NOT NULL DEFAULT 1,
    request_payload     TEXT,
    response_payload    TEXT,
    external_reference  VARCHAR(200),
    status              VARCHAR(20)  NOT NULL,
    error_message       VARCHAR(2000),
    requested_at        TIMESTAMP,
    responded_at        TIMESTAMP,
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_einv_submission_owner_kind CHECK (owner_kind IN ('INVOICE_COMPLIANCE','TRANSPORT')),
    CONSTRAINT ck_einv_submission_status
        CHECK (status IN ('NOT_REQUIRED','PENDING','SUBMITTED','ACCEPTED','REJECTED','FAILED','CANCELLED'))
);
CREATE INDEX ix_einv_submission_tenant_owner ON einv_submission_record (tenant_id, owner_kind, owner_id);
CREATE INDEX ix_einv_submission_tenant_idem  ON einv_submission_record (tenant_id, idempotency_key);

-- Idempotency keys for ComplianceEngine submission calls. The
-- (tenant_id, idempotency_key) UNIQUE constraint is what gives multi-process
-- "first writer wins" semantics: a concurrent caller with the same key will
-- fail to insert, and the engine treats the second call as a duplicate.
CREATE TABLE einv_idempotency (
    id               BIGSERIAL     PRIMARY KEY,
    tenant_id        VARCHAR(64)   NOT NULL,
    idempotency_key  VARCHAR(200)  NOT NULL,
    owner_id         VARCHAR(64)   NOT NULL,
    resulting_status VARCHAR(20)   NOT NULL,
    recorded_at      TIMESTAMP     NOT NULL,
    CONSTRAINT uq_einv_idempotency_tenant_key UNIQUE (tenant_id, idempotency_key)
);
CREATE INDEX ix_einv_idempotency_recorded_at ON einv_idempotency (recorded_at);
