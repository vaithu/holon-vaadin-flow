-- Driver seed (loaded after crm-vehicle-data.sql, see spring.sql.init.data-locations).
INSERT INTO crm_driver (name, licence_number, licence_class, status, phone, email, licence_expiry, hire_date, notes) VALUES
('Elena Lindqvist', 'SE-48213-B', 'B',  'Active',    '+46 70 123 45 67', 'elena.lindqvist@example.com', DATE '2029-05-30', DATE '2019-02-11', 'Pool cars, Stockholm.'),
('Maria Schmidt',   'DE-77120-C', 'C',  'Active',    '+49 151 234 5678', 'maria.schmidt@example.com',    DATE '2027-11-02', DATE '2018-08-20', NULL),
('Karin Holm',      'SE-90377-B', 'B',  'On leave',  '+46 73 987 65 43', 'karin.holm@example.com',       DATE '2028-03-15', DATE '2021-06-01', 'Parental leave until March.'),
('Jonas Berg',      'SE-31559-C1','C1', 'Suspended', NULL,               NULL,                           DATE '2026-12-31', DATE '2017-04-03', 'Licence under review.');
