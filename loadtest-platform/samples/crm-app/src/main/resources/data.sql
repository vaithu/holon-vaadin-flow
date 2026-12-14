-- Four tenants; customer, product and test-user number n belongs to tenant ((n - 1) % 4) + 1.
INSERT INTO tenant (id, tenant_key, name) VALUES
    (1, 'acme', 'Acme Corp'), (2, 'globex', 'Globex'), (3, 'initech', 'Initech'), (4, 'umbrella', 'Umbrella')
ON CONFLICT (id) DO NOTHING;

-- 10,000 deterministic customers. Status: id % 10 = 0 -> Inactive, = 1 -> Prospect, otherwise Active.
-- Names are zero-padded ("Customer 00042") so a search for one name matches exactly one row.
INSERT INTO customer (name, email, city, status, credit_limit, tenant_id)
SELECT 'Customer ' || lpad(g::text, 5, '0'),
       'customer' || lpad(g::text, 5, '0') || '@example.com',
       (ARRAY['Chicago', 'Dallas', 'Denver', 'Houston', 'Phoenix', 'Seattle'])[1 + g % 6],
       CASE g % 10 WHEN 0 THEN 'Inactive' WHEN 1 THEN 'Prospect' ELSE 'Active' END,
       1000 + (g % 50) * 100,
       ((g - 1) % 4) + 1
FROM generate_series(1, 10000) AS g
WHERE NOT EXISTS (SELECT 1 FROM customer);

-- Databases seeded before tenants existed.
UPDATE customer SET tenant_id = ((substring(name FROM 10)::int - 1) % 4) + 1 WHERE tenant_id IS NULL;

-- 2,000 products ("Product 0042", SKU-0042) with enough stock that sustained invoicing does not exhaust it.
INSERT INTO product (tenant_id, sku, name, unit_price_cents, stock, initial_stock)
SELECT ((g - 1) % 4) + 1,
       'SKU-' || lpad(g::text, 4, '0'),
       'Product ' || lpad(g::text, 4, '0'),
       100 + (g % 97) * 25,
       1000000,
       1000000
FROM generate_series(1, 2000) AS g
WHERE NOT EXISTS (SELECT 1 FROM product);
