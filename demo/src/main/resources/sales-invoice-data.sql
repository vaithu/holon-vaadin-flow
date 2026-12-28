-- Sales invoices seed (see spring.sql.init.data-locations, loaded after line-config-data.sql).
-- The line amounts and the invoice totals are derived at the end of this file.
INSERT INTO sales_invoice (number, customer_name, country, place_of_supply, po_number, status, issue_date, due_date, currency, payment_terms, gross, discount, tax, total, item_count, notes, last_activity) VALUES
    ('INV-2026-0106', 'Kumar Traders',         'IN', 'INTRA', 'PO-KT-2291', 'Sent',    DATEADD('DAY', -3, CURRENT_DATE), DATEADD('DAY', 27, CURRENT_DATE), 'INR', 'Net 30', 0, 0, 0, 0, 0, 'Bengaluru plant, phase one.', DATEADD('HOUR', -5, CURRENT_TIMESTAMP)),
    ('INV-2026-0105', 'Shree Ganesh Exports',  'IN', 'INTER', NULL,         'Paid',    DATEADD('DAY', -40, CURRENT_DATE), DATEADD('DAY', -10, CURRENT_DATE), 'INR', 'Net 30', 0, 0, 0, 0, 0, 'Shipped to Gujarat.', DATEADD('DAY', -9, CURRENT_TIMESTAMP)),
    ('INV-2026-0104', 'Helix Robotics SE',     'DE', NULL,    '4500018832', 'Overdue', DATEADD('DAY', -45, CURRENT_DATE), DATEADD('DAY', -15, CURRENT_DATE), 'EUR', 'Net 30', 0, 0, 0, 0, 0, 'Second batch of the Munich cell rollout.', DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
    ('INV-2026-0103', 'Rheinland Pharma GmbH', 'DE', NULL,    NULL,         'Draft',   DATEADD('DAY', -1, CURRENT_DATE), DATEADD('DAY', 59, CURRENT_DATE), 'EUR', 'Net 60', 0, 0, 0, 0, 0, NULL, DATEADD('HOUR', -20, CURRENT_TIMESTAMP)),
    ('INV-2026-0102', 'Acme Corp',             'US', NULL,    'ACME-7781',  'Sent',    DATEADD('DAY', -8, CURRENT_DATE), DATEADD('DAY', 22, CURRENT_DATE), 'USD', 'Net 30', 0, 0, 0, 0, 0, 'Warehouse labelling, Reno site.', DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
    ('INV-2026-0101', 'Bluewater Retail Inc.', 'US', NULL,    NULL,         'Paid',    DATEADD('DAY', -60, CURRENT_DATE), DATEADD('DAY', -30, CURRENT_DATE), 'USD', 'Net 30', 0, 0, 0, 0, 0, NULL, DATEADD('DAY', -28, CURRENT_TIMESTAMP));

INSERT INTO document_line (document_type, document_number, position, item, quantity, rate, discount_pct, tax_rate, taxable, tax, total, attributes) VALUES
    ('INVOICE', 'INV-2026-0106', 1, 'Industrial sensor kit',  4,  8400.00,  0.00, 18.00, 0, 0, 0, 'hsn=9026'),
    ('INVOICE', 'INV-2026-0106', 2, 'Installation service',   12, 1800.00, 10.00, 18.00, 0, 0, 0, 'hsn=9987'),
    ('INVOICE', 'INV-2026-0106', 3, 'Cotton work wear',       20,  950.00,  0.00, 12.00, 0, 0, 0, 'hsn=6203'),
    ('INVOICE', 'INV-2026-0105', 1, 'Steel fasteners (box)',  30, 1250.00,  0.00, 18.00, 0, 0, 0, 'hsn=7318'),
    ('INVOICE', 'INV-2026-0105', 2, 'Annual maintenance',     1, 45000.00,  0.00, 18.00, 0, 0, 0, 'hsn=9987'),
    ('INVOICE', 'INV-2026-0104', 1, 'Robot gripper G2',       6,  1480.00,  5.00, 19.00, 0, 0, 0, 'unit=Stk'),
    ('INVOICE', 'INV-2026-0104', 2, 'Commissioning on site',  16,  135.00,  5.00, 19.00, 0, 0, 0, 'unit=Std'),
    ('INVOICE', 'INV-2026-0104', 3, 'Technical handbook',     6,    49.00,  5.00,  7.00, 0, 0, 0, 'unit=Stk'),
    ('INVOICE', 'INV-2026-0103', 1, 'Safety light curtain',   4,   920.00,  0.00, 19.00, 0, 0, 0, 'unit=Stk'),
    ('INVOICE', 'INV-2026-0103', 2, 'Remote support plan',    12,  390.00,  0.00, 19.00, 0, 0, 0, 'unit=Mon'),
    ('INVOICE', 'INV-2026-0102', 1, 'Barcode scanner',        10,  219.00,  0.00,  7.25, 0, 0, 0, 'poRef=10'),
    ('INVOICE', 'INV-2026-0102', 2, 'Label printer',          3,   489.00,  0.00,  7.25, 0, 0, 0, 'poRef=20'),
    ('INVOICE', 'INV-2026-0102', 3, 'Onboarding workshop',    1,  1600.00,  0.00,  0.00, 0, 0, 0, NULL),
    ('INVOICE', 'INV-2026-0101', 1, 'Thermal labels (case)',  40,   64.00,  0.00,  7.25, 0, 0, 0, NULL),
    ('INVOICE', 'INV-2026-0101', 2, 'Premium support',        1,  2400.00,  0.00,  0.00, 0, 0, 0, NULL);

UPDATE document_line SET taxable = ROUND(quantity * rate * (100 - COALESCE(discount_pct, 0)) / 100, 2)
    WHERE document_type = 'INVOICE';
UPDATE document_line SET tax = ROUND(taxable * COALESCE(tax_rate, 0) / 100, 2), total = 0
    WHERE document_type = 'INVOICE';
UPDATE document_line SET total = taxable + tax WHERE document_type = 'INVOICE';

UPDATE sales_invoice i SET
    gross = (SELECT SUM(ROUND(l.quantity * l.rate, 2)) FROM document_line l WHERE l.document_type = 'INVOICE' AND l.document_number = i.number),
    tax = (SELECT SUM(l.tax) FROM document_line l WHERE l.document_type = 'INVOICE' AND l.document_number = i.number),
    total = (SELECT SUM(l.total) FROM document_line l WHERE l.document_type = 'INVOICE' AND l.document_number = i.number),
    item_count = (SELECT COUNT(*) FROM document_line l WHERE l.document_type = 'INVOICE' AND l.document_number = i.number);
UPDATE sales_invoice SET discount = gross - (total - tax);
