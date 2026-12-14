CREATE TABLE IF NOT EXISTS tenant (
    id         INTEGER      PRIMARY KEY,
    tenant_key VARCHAR(64)  NOT NULL UNIQUE,
    name       VARCHAR(120) NOT NULL
);

CREATE TABLE IF NOT EXISTS customer (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(120) NOT NULL,
    email          VARCHAR(200) NOT NULL,
    city           VARCHAR(80)  NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    credit_limit   INTEGER      NOT NULL,
    version        INTEGER      NOT NULL DEFAULT 0,
    updated_at     TIMESTAMPTZ,
    updated_by     VARCHAR(80)
);
-- Added in Phase 9; existing databases are backfilled by data.sql.
ALTER TABLE customer ADD COLUMN IF NOT EXISTS tenant_id INTEGER;

CREATE INDEX IF NOT EXISTS customer_name_idx ON customer (name);
CREATE INDEX IF NOT EXISTS customer_status_idx ON customer (status);
CREATE INDEX IF NOT EXISTS customer_tenant_name_idx ON customer (tenant_id, name);

CREATE TABLE IF NOT EXISTS customer_audit (
    id               BIGSERIAL PRIMARY KEY,
    customer_id      BIGINT       NOT NULL REFERENCES customer (id),
    username         VARCHAR(80)  NOT NULL,
    session_hash     VARCHAR(32)  NOT NULL,
    old_credit_limit INTEGER      NOT NULL,
    new_credit_limit INTEGER      NOT NULL,
    saved_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);
-- The tenant of the user who saved; compared with the customer's tenant by the evidence endpoint.
ALTER TABLE customer_audit ADD COLUMN IF NOT EXISTS tenant_id INTEGER;

CREATE INDEX IF NOT EXISTS customer_audit_customer_idx ON customer_audit (customer_id);

CREATE TABLE IF NOT EXISTS product (
    id               BIGSERIAL PRIMARY KEY,
    tenant_id        INTEGER      NOT NULL REFERENCES tenant (id),
    sku              VARCHAR(40)  NOT NULL,
    name             VARCHAR(120) NOT NULL,
    unit_price_cents INTEGER      NOT NULL,
    stock            INTEGER      NOT NULL CHECK (stock >= 0),
    initial_stock    INTEGER      NOT NULL,
    version          INTEGER      NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, sku)
);

CREATE INDEX IF NOT EXISTS product_tenant_name_idx ON product (tenant_id, name);

CREATE TABLE IF NOT EXISTS stock_movement (
    id           BIGSERIAL PRIMARY KEY,
    tenant_id    INTEGER      NOT NULL,
    product_id   BIGINT       NOT NULL REFERENCES product (id),
    quantity     INTEGER      NOT NULL,
    reason       VARCHAR(40)  NOT NULL,
    reference    VARCHAR(40),
    username     VARCHAR(80)  NOT NULL,
    session_hash VARCHAR(32)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS stock_movement_product_idx ON stock_movement (product_id);

CREATE SEQUENCE IF NOT EXISTS invoice_number_seq;

CREATE TABLE IF NOT EXISTS invoice (
    id           BIGSERIAL PRIMARY KEY,
    tenant_id    INTEGER      NOT NULL,
    number       VARCHAR(20)  NOT NULL UNIQUE,
    customer_id  BIGINT       NOT NULL REFERENCES customer (id),
    total_cents  BIGINT       NOT NULL,
    username     VARCHAR(80)  NOT NULL,
    session_hash VARCHAR(32)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS invoice_tenant_idx ON invoice (tenant_id, id DESC);

CREATE TABLE IF NOT EXISTS invoice_line (
    id               BIGSERIAL PRIMARY KEY,
    invoice_id       BIGINT  NOT NULL REFERENCES invoice (id),
    product_id       BIGINT  NOT NULL REFERENCES product (id),
    quantity         INTEGER NOT NULL CHECK (quantity > 0),
    unit_price_cents INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS invoice_line_invoice_idx ON invoice_line (invoice_id);
