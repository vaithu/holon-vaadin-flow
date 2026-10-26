CREATE TABLE orders (
    id              VARCHAR(64)  PRIMARY KEY,
    customer_name   VARCHAR(200),
    shipping_address VARCHAR(500),
    version         BIGINT       NOT NULL DEFAULT 0
);
