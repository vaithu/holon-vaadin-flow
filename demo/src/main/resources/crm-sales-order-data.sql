-- Sales orders seed (see spring.sql.init.data-locations). Subtotal, total and item count are derived from the lines at the end.
INSERT INTO sales_order (number, customer_name, contact, email, phone, status, ordered_at, currency, subtotal, discount, delivery, tax_pct, total, item_count, notes) VALUES
    ('SO-88212', 'Helix Robotics SE', 'Jonas Keller', 'j.keller@helix-robotics.de', '+49 89 5550 1042', 'New', DATEADD('HOUR', -2, CURRENT_TIMESTAMP), 'EUR', 0, 0.00, 39.00, 20.00, 0, 0, 'Deliver to the loading dock, call ahead.'),
    ('SO-88211', 'Lumen Health AG', 'Dr. Anna Berger', 'a.berger@lumen-health.at', '+43 1 5550 1041', 'New', DATEADD('HOUR', -5, CURRENT_TIMESTAMP), 'EUR', 0, 25.00, 39.00, 21.00, 0, 0, NULL),
    ('SO-88210', 'PrahaTech s.r.o.', 'Petr Novak', 'petr.novak@prahatech.cz', '+420 2 5550 1040', 'New', DATEADD('HOUR', -20, CURRENT_TIMESTAMP), 'EUR', 0, 0.00, 19.90, 21.00, 0, 0, NULL),
    ('SO-88209', 'TechGuard Security AG', 'Lukas Meier', 'l.meier@techguard.ch', '+41 44 555 10 39', 'Confirmed', DATEADD('HOUR', -30, CURRENT_TIMESTAMP), 'EUR', 0, 25.00, 39.00, 21.00, 0, 0, 'Deliver to the loading dock, call ahead.'),
    ('SO-88208', 'Nordwind Logistik GmbH', 'Sabine Vogt', 's.vogt@nordwind-logistik.de', '+49 40 5550 1038', 'Confirmed', DATEADD('HOUR', -50, CURRENT_TIMESTAMP), 'EUR', 0, 25.00, 0.00, 19.00, 0, 0, NULL),
    ('SO-88207', 'Alpenblick Hotels AG', 'Marco Steiner', 'm.steiner@alpenblick.ch', '+41 81 555 10 37', 'Confirmed', DATEADD('HOUR', -70, CURRENT_TIMESTAMP), 'EUR', 0, 0.00, 19.90, 19.00, 0, 0, NULL),
    ('SO-88206', 'Baltic Freight OU', 'Mari Tamm', 'mari.tamm@balticfreight.ee', '+372 555 1036', 'Shipped', DATEADD('HOUR', -100, CURRENT_TIMESTAMP), 'EUR', 0, 50.00, 9.90, 19.00, 0, 0, 'Deliver to the loading dock, call ahead.'),
    ('SO-88205', 'Kovac Engineering d.o.o.', 'Ivana Kovac', 'ivana@kovac-eng.hr', '+385 1 555 1035', 'Shipped', DATEADD('HOUR', -140, CURRENT_TIMESTAMP), 'EUR', 0, 0.00, 0.00, 20.00, 0, 0, NULL),
    ('SO-88204', 'Fjord Marine AS', 'Ingrid Solheim', 'ingrid@fjordmarine.no', '+47 555 10 33', 'Fulfilled', DATEADD('HOUR', -220, CURRENT_TIMESTAMP), 'EUR', 0, 25.00, 19.90, 25.00, 0, 0, NULL),
    ('SO-88203', 'Vienna Retail Group', 'Thomas Gruber', 't.gruber@vrg.at', '+43 1 5550 1032', 'Fulfilled', DATEADD('HOUR', -300, CURRENT_TIMESTAMP), 'EUR', 0, 0.00, 39.00, 25.00, 0, 0, 'Deliver to the loading dock, call ahead.'),
    ('SO-88202', 'Solaris Energy SA', 'Camille Roche', 'c.roche@solaris-energy.fr', '+33 1 55 50 10 31', 'Fulfilled', DATEADD('HOUR', -420, CURRENT_TIMESTAMP), 'EUR', 0, 50.00, 39.00, 19.00, 0, 0, NULL),
    ('SO-88201', 'Danube Steelworks Kft.', 'Balazs Horvath', 'b.horvath@danubesteel.hu', '+36 1 555 1029', 'New', DATEADD('HOUR', -560, CURRENT_TIMESTAMP), 'EUR', 0, 0.00, 0.00, 21.00, 0, 0, NULL);

INSERT INTO sales_order_line (order_number, position, description, quantity, unit_price) VALUES
    ('SO-88212', 1, 'Gateway controller', 6, 480.00),
    ('SO-88212', 2, 'Cable kit, 5 m', 12, 18.90),
    ('SO-88212', 3, 'Industrial sensor module', 10, 120.00),
    ('SO-88212', 4, 'Mounting bracket set', 2, 24.50),
    ('SO-88211', 1, 'Handheld scanner', 9, 310.00),
    ('SO-88211', 2, 'Docking station', 11, 95.00),
    ('SO-88211', 3, 'Industrial sensor module', 1, 120.00),
    ('SO-88210', 1, 'Docking station', 8, 95.00),
    ('SO-88210', 2, 'Handheld scanner', 3, 310.00),
    ('SO-88210', 3, 'Cable kit, 5 m', 11, 18.90),
    ('SO-88209', 1, 'Docking station', 11, 95.00),
    ('SO-88209', 2, 'Industrial sensor module', 2, 120.00),
    ('SO-88209', 3, 'Gateway controller', 10, 480.00),
    ('SO-88209', 4, 'Mounting bracket set', 1, 24.50),
    ('SO-88208', 1, 'Cable kit, 5 m', 3, 18.90),
    ('SO-88208', 2, 'Industrial sensor module', 1, 120.00),
    ('SO-88207', 1, 'Service licence, annual', 12, 900.00),
    ('SO-88207', 2, 'Industrial sensor module', 7, 120.00),
    ('SO-88206', 1, 'Power supply 24V', 6, 65.00),
    ('SO-88206', 2, 'Gateway controller', 3, 480.00),
    ('SO-88206', 3, 'Mounting bracket set', 9, 24.50),
    ('SO-88206', 4, 'Industrial sensor module', 11, 120.00),
    ('SO-88205', 1, 'Service licence, annual', 8, 900.00),
    ('SO-88205', 2, 'Industrial sensor module', 2, 120.00),
    ('SO-88204', 1, 'Mounting bracket set', 4, 24.50),
    ('SO-88204', 2, 'Cable kit, 5 m', 3, 18.90),
    ('SO-88204', 3, 'Docking station', 8, 95.00),
    ('SO-88204', 4, 'Handheld scanner', 6, 310.00),
    ('SO-88203', 1, 'Docking station', 2, 95.00),
    ('SO-88203', 2, 'Industrial sensor module', 1, 120.00),
    ('SO-88202', 1, 'Handheld scanner', 12, 310.00),
    ('SO-88202', 2, 'Cable kit, 5 m', 7, 18.90),
    ('SO-88201', 1, 'Docking station', 10, 95.00),
    ('SO-88201', 2, 'Handheld scanner', 10, 310.00),
    ('SO-88201', 3, 'Cable kit, 5 m', 6, 18.90),
    ('SO-88201', 4, 'Mounting bracket set', 11, 24.50);

UPDATE sales_order o SET
    subtotal = (SELECT COALESCE(SUM(l.unit_price * l.quantity), 0) FROM sales_order_line l WHERE l.order_number = o.number),
    item_count = (SELECT COUNT(*) FROM sales_order_line l WHERE l.order_number = o.number);

UPDATE sales_order SET total = ROUND((subtotal - COALESCE(discount, 0) + COALESCE(delivery, 0)) * (1 + COALESCE(tax_pct, 0) / 100), 2);
