-- CRM quotations seed (loaded after crm-customer-data.sql, see spring.sql.init.data-locations).
-- Subtotal, total and item count are derived from the lines at the end of this file.
INSERT INTO crm_quotation (number, customer_name, contact, email, status, issue_date, valid_until, currency, payment_terms, owner, subtotal, discount_pct, tax_pct, total, item_count, notes, last_activity) VALUES
    ('Q-2026-1042', 'Helix Robotics SE',   'Jonas Keller',     'j.keller@helix-robotics.de',  'Sent',     DATEADD('DAY', -4, CURRENT_DATE),  DATEADD('DAY', 26, CURRENT_DATE),  'EUR', 'Net 30', 'Elena Lindqvist', 0, 5.00, 19.00, 0, 0, 'Framework price for the Munich cell rollout. Delivery in two batches.', DATEADD('HOUR', -3, CURRENT_TIMESTAMP)),
    ('Q-2026-1041', 'Lumen Health AG',     'Dr. Anna Berger',  'a.berger@lumen-health.at',    'Accepted', DATEADD('DAY', -12, CURRENT_DATE), DATEADD('DAY', 18, CURRENT_DATE),  'EUR', 'Net 45', 'Maria Schmidt',   0, 8.00, 20.00, 0, 0, 'Accepted on the call, purchase order to follow.', DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
    ('Q-2026-1040', 'PrahaTech s.r.o.',    'Petr Novak',       'petr.novak@prahatech.cz',     'Draft',    DATEADD('DAY', -1, CURRENT_DATE),  DATEADD('DAY', 29, CURRENT_DATE),  'EUR', 'Net 30', 'Elena Lindqvist', 0, 0.00, 21.00, 0, 0, 'Waiting for the final seat count before sending.', DATEADD('HOUR', -20, CURRENT_TIMESTAMP)),
    ('Q-2026-1039', 'TechGuard Security AG','Lukas Meier',     'l.meier@techguard.ch',        'Sent',     DATEADD('DAY', -9, CURRENT_DATE),  DATEADD('DAY', 3, CURRENT_DATE),   'EUR', 'Net 30', 'Tomas Brandt',    0, 3.00, 8.10,  0, 0, 'Expires soon, follow up on Thursday.', DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
    ('Q-2026-1038', 'Nordwind Logistik GmbH','Sabine Vogt',    's.vogt@nordwind-logistik.de', 'Rejected', DATEADD('DAY', -21, CURRENT_DATE), DATEADD('DAY', 9, CURRENT_DATE),   'EUR', 'Net 14', 'Tomas Brandt',    0, 0.00, 19.00, 0, 0, 'Lost to a competitor on price.', DATEADD('DAY', -6, CURRENT_TIMESTAMP)),
    ('Q-2026-1037', 'Alpenblick Hotels AG','Marco Steiner',    'm.steiner@alpenblick.ch',     'Accepted', DATEADD('DAY', -18, CURRENT_DATE), DATEADD('DAY', 12, CURRENT_DATE),  'EUR', 'Net 30', 'Maria Schmidt',   0, 10.00, 8.10, 0, 0, 'Seasonal fit-out for three properties.', DATEADD('DAY', -5, CURRENT_TIMESTAMP)),
    ('Q-2026-1036', 'Baltic Freight OU',   'Mari Tamm',        'mari.tamm@balticfreight.ee',  'Expired',  DATEADD('DAY', -52, CURRENT_DATE), DATEADD('DAY', -22, CURRENT_DATE), 'EUR', 'Net 30', 'Elena Lindqvist', 0, 0.00, 22.00, 0, 0, 'No answer after two reminders.', DATEADD('DAY', -22, CURRENT_TIMESTAMP)),
    ('Q-2026-1035', 'Kovac Engineering d.o.o.','Ivana Kovac',  'ivana@kovac-eng.hr',          'Sent',     DATEADD('DAY', -6, CURRENT_DATE),  DATEADD('DAY', 24, CURRENT_DATE),  'EUR', 'Net 30', 'Tomas Brandt',    0, 4.00, 25.00, 0, 0, 'Includes on-site commissioning.', DATEADD('DAY', -3, CURRENT_TIMESTAMP)),
    ('Q-2026-1034', 'Rheinland Pharma GmbH','Dr. Klaus Brandt', 'k.brandt@rheinland-pharma.de','Draft',    DATEADD('DAY', -2, CURRENT_DATE),  DATEADD('DAY', 28, CURRENT_DATE),  'EUR', 'Net 60', 'Maria Schmidt',   0, 6.00, 19.00, 0, 0, 'Pending legal review of the service terms.', DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
    ('Q-2026-1033', 'Fjord Marine AS',     'Ingrid Solheim',   'ingrid@fjordmarine.no',       'Accepted', DATEADD('DAY', -30, CURRENT_DATE), DATEADD('DAY', 0, CURRENT_DATE),   'EUR', 'Net 30', 'Elena Lindqvist', 0, 2.00, 25.00, 0, 0, 'Converted to sales order SO-88213.', DATEADD('DAY', -14, CURRENT_TIMESTAMP)),
    ('Q-2026-1032', 'Vienna Retail Group', 'Thomas Gruber',    't.gruber@vrg.at',             'Rejected', DATEADD('DAY', -27, CURRENT_DATE), DATEADD('DAY', 3, CURRENT_DATE),   'EUR', 'Net 30', 'Maria Schmidt',   0, 0.00, 20.00, 0, 0, 'Budget frozen until next quarter.', DATEADD('DAY', -10, CURRENT_TIMESTAMP)),
    ('Q-2026-1031', 'Solaris Energy SA',   'Camille Roche',    'c.roche@solaris-energy.fr',   'Sent',     DATEADD('DAY', -3, CURRENT_DATE),  DATEADD('DAY', 27, CURRENT_DATE),  'EUR', 'Net 45', 'Tomas Brandt',    0, 7.00, 20.00, 0, 0, 'Tender response, two option variants priced.', DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
    ('Q-2026-1030', 'Medi-Care Praxis KG', 'Dr. Eva Hofer',    'eva.hofer@medicare-praxis.de','Draft',    DATEADD('DAY', 0, CURRENT_DATE),   DATEADD('DAY', 30, CURRENT_DATE),  'EUR', 'Net 14', 'Elena Lindqvist', 0, 0.00, 19.00, 0, 0, 'First draft from the call notes.', DATEADD('MINUTE', -35, CURRENT_TIMESTAMP)),
    ('Q-2026-1029', 'Danube Steelworks Kft.','Balazs Horvath', 'b.horvath@danubesteel.hu',    'Expired',  DATEADD('DAY', -48, CURRENT_DATE), DATEADD('DAY', -18, CURRENT_DATE), 'EUR', 'Net 30', 'Tomas Brandt',    0, 5.00, 27.00, 0, 0, 'Re-quote requested for spring.', DATEADD('DAY', -18, CURRENT_TIMESTAMP));

INSERT INTO crm_quotation_line (quotation_number, position, description, quantity, unit_price, discount_pct) VALUES
    ('Q-2026-1042', 1, 'Robot cell RX-200, 6 axis',           4, 38500.00, 0.00),
    ('Q-2026-1042', 2, 'Safety fence and light curtain kit',  4,  4200.00, 5.00),
    ('Q-2026-1042', 3, 'Commissioning, on site (days)',       12,  1150.00, 0.00),
    ('Q-2026-1042', 4, 'Operator training (seats)',            8,   650.00, 0.00),
    ('Q-2026-1041', 1, 'Patient portal licence, annual',       1, 64000.00, 0.00),
    ('Q-2026-1041', 2, 'Data migration package',               1, 12500.00, 0.00),
    ('Q-2026-1041', 3, 'Premium support 24/7, annual',         1,  9800.00, 10.00),
    ('Q-2026-1040', 1, 'Analytics suite, named seats',        40,   480.00, 0.00),
    ('Q-2026-1040', 2, 'Onboarding workshop (days)',           3,  1400.00, 0.00),
    ('Q-2026-1039', 1, 'Endpoint protection, per device',    250,    38.00, 0.00),
    ('Q-2026-1039', 2, 'Managed detection and response',      12,  1650.00, 0.00),
    ('Q-2026-1038', 1, 'Fleet tracking units',                60,   219.00, 0.00),
    ('Q-2026-1038', 2, 'Telematics platform, monthly',        12,   890.00, 0.00),
    ('Q-2026-1037', 1, 'Room control panels',                 96,   410.00, 0.00),
    ('Q-2026-1037', 2, 'Gateway and network equipment',        3,  3150.00, 0.00),
    ('Q-2026-1037', 3, 'Installation (days)',                 18,  1050.00, 0.00),
    ('Q-2026-1036', 1, 'Warehouse scanners',                  30,   520.00, 0.00),
    ('Q-2026-1036', 2, 'Docking stations',                    30,    95.00, 0.00),
    ('Q-2026-1035', 1, 'CNC controller upgrade kit',           5,  7400.00, 0.00),
    ('Q-2026-1035', 2, 'Commissioning, on site (days)',        6,  1100.00, 0.00),
    ('Q-2026-1035', 3, 'Spare parts bundle',                   1,  2380.00, 0.00),
    ('Q-2026-1034', 1, 'Batch tracking module',                1, 28000.00, 0.00),
    ('Q-2026-1034', 2, 'Validation documentation (IQ/OQ)',     1,  9500.00, 0.00),
    ('Q-2026-1034', 3, 'Service agreement, annual',            1,  6400.00, 0.00),
    ('Q-2026-1033', 1, 'Deck sensor array',                   14,  2850.00, 0.00),
    ('Q-2026-1033', 2, 'Marine-grade enclosure',              14,   740.00, 0.00),
    ('Q-2026-1032', 1, 'Point-of-sale terminals',             48,   690.00, 0.00),
    ('Q-2026-1032', 2, 'Store back-office licences',          12,   320.00, 0.00),
    ('Q-2026-1031', 1, 'Inverter monitoring gateway',         22,  1480.00, 0.00),
    ('Q-2026-1031', 2, 'Cloud monitoring, per site, annual',  22,   360.00, 0.00),
    ('Q-2026-1031', 3, 'Option B: extended warranty (years)',  3,  4100.00, 0.00),
    ('Q-2026-1030', 1, 'Practice management licence',          6,   240.00, 0.00),
    ('Q-2026-1030', 2, 'Appointment reminders, annual',        1,   780.00, 0.00),
    ('Q-2026-1029', 1, 'Furnace sensor modules',              40,   315.00, 0.00),
    ('Q-2026-1029', 2, 'Calibration service (days)',           4,   980.00, 0.00);

-- Temporary volume seed: 100 more quotations (Q-2026-1100..1199) with two lines each, to try paging and positionOf.
INSERT INTO crm_quotation (number, customer_name, contact, email, status, issue_date, valid_until, currency, payment_terms, owner, subtotal, discount_pct, tax_pct, total, item_count, notes, last_activity)
SELECT 'Q-2026-' || (1100 + x), 'Volume Customer ' || LPAD(CAST(x AS VARCHAR), 3, '0'), 'Contact ' || x, 'contact' || x || '@volume.example',
    CASE MOD(x, 5) WHEN 0 THEN 'Draft' WHEN 1 THEN 'Sent' WHEN 2 THEN 'Accepted' WHEN 3 THEN 'Rejected' ELSE 'Expired' END,
    DATEADD('DAY', -x, CURRENT_DATE), DATEADD('DAY', 30 - x, CURRENT_DATE), 'EUR', 'Net 30', 'Maria Schmidt', 0, MOD(x, 10), 19.00, 0, 0,
    'Generated volume row ' || x, DATEADD('HOUR', -x, CURRENT_TIMESTAMP)
FROM SYSTEM_RANGE(0, 99);

INSERT INTO crm_quotation_line (quotation_number, position, description, quantity, unit_price, discount_pct)
SELECT 'Q-2026-' || (1100 + x), p, 'Volume line ' || p, 1 + MOD(x, 7), 100.00 * (1 + MOD(x * p, 13)), 0.00
FROM SYSTEM_RANGE(0, 99) r(x) CROSS JOIN SYSTEM_RANGE(1, 2) s(p);

UPDATE crm_quotation q SET
    subtotal = (SELECT COALESCE(SUM(l.unit_price * l.quantity * (1 - COALESCE(l.discount_pct, 0) / 100)), 0) FROM crm_quotation_line l WHERE l.quotation_number = q.number),
    item_count = (SELECT COUNT(*) FROM crm_quotation_line l WHERE l.quotation_number = q.number);

UPDATE crm_quotation SET total = ROUND(subtotal * (1 - COALESCE(discount_pct, 0) / 100) * (1 + COALESCE(tax_pct, 0) / 100), 2);
