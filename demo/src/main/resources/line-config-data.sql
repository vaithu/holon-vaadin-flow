-- Line item configuration (see spring.sql.init.data-locations). The line editor of quotations and sales invoices is
-- built from these rows: a new column, tax or customer discount is a new row, not new code.
-- Conditions read "key=v1,v2; key2=v" over the document context (country, docType, placeOfSupply, customer).
-- The optional visible_to and editable_by columns list permissions (comma separated) that may see or change a
-- column, e.g. visible_to = 'LINES_DISCOUNT'; NULL means everyone. The view supplies the user's permission check.

INSERT INTO line_field (field_key, label, kind, field_type, conditions, position, width, detail, required) VALUES
    ('item',        'Item',          'INPUT',    'LOOKUP',  NULL,                        10,  '240px', FALSE, TRUE),
    ('hsn',         'HSN/SAC',       'INPUT',    'TEXT',    'country=IN',                20,  '100px', FALSE, FALSE),
    ('quantity',    'Qty',           'INPUT',    'DECIMAL', NULL,                        40,  '90px',  FALSE, TRUE),
    ('unit',        'Unit',          'INPUT',    'TEXT',    'country=DE',                45,  '80px',  FALSE, FALSE),
    ('rate',        'Rate',          'INPUT',    'MONEY',   NULL,                        50,  '130px', FALSE, TRUE),
    ('discountPct', 'Disc. %',       'INPUT',    'PERCENT', NULL,                        55,  '110px',  FALSE, FALSE),
    ('taxRate',     'GST %',         'INPUT',    'PERCENT', 'country=IN',                60,  '100px',  FALSE, FALSE),
    ('taxRate',     'VAT %',         'INPUT',    'PERCENT', 'country=DE',                60,  '100px',  FALSE, FALSE),
    ('taxRate',     'Sales tax %',   'INPUT',    'PERCENT', 'country=US',                60,  '110px',  FALSE, FALSE),
    ('net',         'Amount',        'COMPUTED', 'MONEY',   NULL,                        70,  '110px', FALSE, FALSE),
    ('taxable',     'Taxable',       'COMPUTED', 'MONEY',   'country=IN',                75,  '110px', FALSE, FALSE),
    ('tax',         'Tax',           'COMPUTED', 'MONEY',   NULL,                        80,  '100px', FALSE, FALSE),
    ('total',       'Total',         'COMPUTED', 'MONEY',   NULL,                        90,  '120px', FALSE, FALSE),
    ('description', 'Description',   'INPUT',    'TEXT',    NULL,                        100, NULL,    TRUE,  FALSE),
    ('poRef',       'PO line ref',   'INPUT',    'TEXT',    'docType=INVOICE',           110, NULL,    TRUE,  FALSE);

-- India splits GST into central and state halves within a state and charges integrated GST across states.
INSERT INTO tax_rule (code, label, share, conditions, position) VALUES
    ('CGST', 'CGST',      0.5000, 'country=IN; placeOfSupply=INTRA', 10),
    ('SGST', 'SGST',      0.5000, 'country=IN; placeOfSupply=INTRA', 20),
    ('IGST', 'IGST',      1.0000, 'country=IN; placeOfSupply=INTER', 30),
    ('VAT',  'VAT',       1.0000, 'country=DE',                      40),
    ('STX',  'Sales tax', 1.0000, 'country=US',                      50);

INSERT INTO catalog_item (country, name, item_group, hsn, unit, rate, tax_rate) VALUES
    ('IN', 'Steel fasteners (box)',      'GOODS',    '7318', 'box', 1250.00, 18.00),
    ('IN', 'Industrial sensor kit',      'GOODS',    '9026', 'pc',  8400.00, 18.00),
    ('IN', 'Cotton work wear',           'GOODS',    '6203', 'pc',   950.00, 12.00),
    ('IN', 'Installation service',       'SERVICES', '9987', 'hr',  1800.00, 18.00),
    ('IN', 'Annual maintenance',         'SERVICES', '9987', 'yr', 45000.00, 18.00),
    ('DE', 'Robot gripper G2',           'GOODS',    NULL,   'Stk',  1480.00, 19.00),
    ('DE', 'Safety light curtain',       'GOODS',    NULL,   'Stk',   920.00, 19.00),
    ('DE', 'Technical handbook',         'GOODS',    NULL,   'Stk',    49.00,  7.00),
    ('DE', 'Commissioning on site',      'SERVICES', NULL,   'Std',   135.00, 19.00),
    ('DE', 'Remote support plan',        'SERVICES', NULL,   'Mon',   390.00, 19.00),
    ('US', 'Barcode scanner',            'GOODS',    NULL,   'ea',    219.00,  7.25),
    ('US', 'Label printer',              'GOODS',    NULL,   'ea',    489.00,  7.25),
    ('US', 'Thermal labels (case)',      'GOODS',    NULL,   'case',   64.00,  7.25),
    ('US', 'Onboarding workshop',        'SERVICES', NULL,   'day',  1600.00,  0.00),
    ('US', 'Premium support',            'SERVICES', NULL,   'yr',   2400.00,  0.00);

-- Customer discounts: per line (for an item or an item group) or on the whole document.
INSERT INTO discount_agreement (customer, scope, item, item_group, percent, valid_from, valid_to) VALUES
    ('Kumar Traders',     'LINE',     NULL, 'SERVICES', 10.00, NULL, NULL),
    ('Kumar Traders',     'DOCUMENT', NULL, NULL,        5.00, NULL, NULL),
    ('Helix Robotics SE', 'LINE',     NULL, NULL,        5.00, NULL, NULL),
    ('Acme Corp',         'DOCUMENT', NULL, NULL,        3.00, NULL, NULL);

-- The seeded quotations are German business.
UPDATE crm_quotation SET country = 'DE' WHERE country IS NULL;
