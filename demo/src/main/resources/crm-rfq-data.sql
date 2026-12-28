-- RFQ seed (loaded after crm-quotation-data.sql, see spring.sql.init.data-locations).
INSERT INTO crm_rfq (number, title, supplier_name, contact, email, status, response_deadline, currency, budget, owner, notes) VALUES
('RFQ-2026-1003', 'Industrial servo drives, 40 units', 'Nordic Motion AB', 'Karin Holm',    'karin.holm@nordicmotion.se', 'Sent',          DATEADD('DAY', 2, CURRENT_DATE),  'EUR', 86000.00, 'Elena Lindqvist', 'Need delivery before the Munich cell rollout.'),
('RFQ-2026-1002', 'Packaging film, annual contract', 'PolyWrap GmbH',   'Jonas Weber',   'j.weber@polywrap.de',       'Quote received', DATEADD('DAY', -3, CURRENT_DATE), 'EUR', 24500.00, 'Maria Schmidt',   'Two quotes still to compare.'),
('RFQ-2026-1001', 'Forklift maintenance service',      'LiftCare s.r.o.', 'Petr Novak',    'petr.novak@liftcare.cz',    'Draft',          DATEADD('DAY', 14, CURRENT_DATE), 'EUR', 9800.00,  'Elena Lindqvist', NULL);
