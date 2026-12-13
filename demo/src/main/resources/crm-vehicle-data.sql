-- Vehicle seed (loaded after crm-rfq-data.sql, see spring.sql.init.data-locations).
INSERT INTO crm_vehicle (plate, make, model, model_year, fuel_type, mileage, assigned_to, location, purchase_date, purchase_price, notes) VALUES
('AB-123-CD', 'Volvo',    'XC60',    2022, 'Hybrid',   41200, 'Elena Lindqvist', 'Stockholm', DATE '2022-03-14', 52900.00, 'Service due in March.'),
('EF-456-GH', 'Renault',  'Master',  2020, 'Diesel',   128400, 'Maria Schmidt',  'Munich',    DATE '2020-06-02', 31800.00, NULL),
('IJ-789-KL', 'Tesla',    'Model 3', 2023, 'Electric', 18900, 'Karin Holm',      'Gothenburg',DATE '2023-09-21', 44500.00, 'Pool car.');
