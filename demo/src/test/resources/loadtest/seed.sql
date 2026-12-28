-- PostgreSQL volume seed for the load test (DemoLoadTest). Run after the app has created the schema.
-- Row counts come from the psql variables :customers, :quotations and :invoices.

INSERT INTO crm_customer (number, name, legal_name, vat_id, city, region, tier, status, owner, industry, payment_terms,
                          open_ar, arr, open_orders, contacts, overdue_days, vip, last_activity, created_at)
SELECT 'C-LT-' || LPAD(x::text, 6, '0'),
       'Load Customer ' || LPAD(x::text, 6, '0'),
       'Load Customer ' || LPAD(x::text, 6, '0') || ' GmbH',
       'DE ' || (100000000 + x),
       (ARRAY['Munich', 'Prague', 'Vienna', 'Zurich', 'Hamburg', 'Lyon', 'Madrid', 'Oslo'])[1 + x % 8],
       'EMEA',
       (ARRAY['T1', 'T2', 'T3'])[1 + x % 3],
       (ARRAY['Active', 'Active', 'At risk', 'Churned'])[1 + x % 4],
       (ARRAY['Elena Lindqvist', 'Maria Schmidt', 'Jonas Keller'])[1 + x % 3],
       (ARRAY['Technology', 'Logistics', 'Health', 'Retail', 'Energy'])[1 + x % 5],
       (ARRAY['Net 14', 'Net 30', 'Net 60'])[1 + x % 3],
       (x % 50) * 100.00, (x % 200) * 5000.00, x % 6, 1 + x % 9, x % 40, x % 17 = 0,
       now() - (x % 720) * interval '1 hour', now() - (x % 365) * interval '1 day'
FROM generate_series(1, :customers) AS g(x);

INSERT INTO crm_quotation (number, customer_name, contact, email, status, issue_date, valid_until, currency, payment_terms,
                           owner, subtotal, discount_pct, tax_pct, total, item_count, notes, last_activity)
SELECT 'Q-LT-' || LPAD(x::text, 6, '0'),
       'Load Customer ' || LPAD((1 + x % :customers)::text, 6, '0'),
       'Contact ' || x, 'contact' || x || '@load.example',
       (ARRAY['Draft', 'Sent', 'Accepted', 'Rejected', 'Expired'])[1 + x % 5],
       current_date - (x % 300), current_date + 30 - (x % 300), 'EUR', 'Net 30',
       (ARRAY['Maria Schmidt', 'Elena Lindqvist'])[1 + x % 2],
       0, x % 10, 19.00, 0, 0, 'Load test quotation ' || x, now() - (x % 5000) * interval '1 minute'
FROM generate_series(1, :quotations) AS g(x);

INSERT INTO crm_quotation_line (quotation_number, position, description, quantity, unit_price, discount_pct)
SELECT 'Q-LT-' || LPAD(x::text, 6, '0'), p, 'Load line ' || p, 1 + x % 7, 100.00 * (1 + (x * p) % 13), 0.00
FROM generate_series(1, :quotations) AS g(x) CROSS JOIN generate_series(1, 2) AS s(p);

UPDATE crm_quotation q SET
    subtotal = l.sub, item_count = l.cnt,
    total = ROUND(l.sub * (1 - COALESCE(q.discount_pct, 0) / 100) * (1 + COALESCE(q.tax_pct, 0) / 100), 2)
FROM (SELECT quotation_number, SUM(unit_price * quantity) AS sub, COUNT(*) AS cnt
      FROM crm_quotation_line GROUP BY quotation_number) l
WHERE l.quotation_number = q.number AND q.number LIKE 'Q-LT-%';

INSERT INTO invoice (number, supplier_name, supplier_ref, status, issue_date, due_date, currency, amount, tax_pct, total,
                     notes, last_activity)
SELECT 'INV-LT-' || LPAD(x::text, 6, '0'),
       'Load Supplier ' || LPAD((1 + x % 500)::text, 4, '0'),
       'LS-' || x,
       (ARRAY['Open', 'Paid', 'Overdue', 'Disputed'])[1 + x % 4],
       current_date - (x % 200), current_date + 30 - (x % 200), 'EUR',
       100.00 + (x % 900) * 10, 19.00, ROUND((100.00 + (x % 900) * 10) * 1.19, 2),
       'Load test invoice ' || x, now() - (x % 5000) * interval '1 minute'
FROM generate_series(1, :invoices) AS g(x);

ANALYZE;
