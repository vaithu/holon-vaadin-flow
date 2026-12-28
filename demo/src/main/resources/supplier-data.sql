-- Suppliers seed (see spring.sql.init.data-locations).
INSERT INTO supplier (number, name, category, contact, email, city, country, payment_terms, status, last_activity) VALUES
    ('S-0001', 'Nordic Steel AB',          'Raw materials', 'Erik Lund',        'erik.lund@nordicsteel.se',      'Gothenburg', 'Sweden',      'Net 30', 'Active',  DATEADD('HOUR', -3,  CURRENT_TIMESTAMP)),
    ('S-0002', 'Brenner Elektronik GmbH',  'Electronics',   'Katrin Brenner',   'k.brenner@brenner-elektronik.de','Stuttgart',  'Germany',     'Net 45', 'Active',  DATEADD('DAY',  -1,  CURRENT_TIMESTAMP)),
    ('S-0003', 'Adriatic Packaging d.o.o.','Packaging',     'Ivan Maric',       'ivan@adriatic-pack.hr',         'Split',      'Croatia',     'Net 30', 'Active',  DATEADD('DAY',  -2,  CURRENT_TIMESTAMP)),
    ('S-0004', 'Lumina Optics SA',         'Components',    'Claire Dubois',    'c.dubois@lumina-optics.fr',     'Lyon',       'France',      'Net 60', 'On hold', DATEADD('DAY',  -9,  CURRENT_TIMESTAMP)),
    ('S-0005', 'Tatra Logistics s.r.o.',   'Logistics',     'Peter Horvath',    'p.horvath@tatra-log.sk',        'Bratislava', 'Slovakia',    'Net 14', 'Active',  DATEADD('HOUR', -20, CURRENT_TIMESTAMP)),
    ('S-0006', 'Quartz Software Ltd',      'Software',      'Amelia Hart',      'amelia@quartz-software.co.uk',  'Bristol',    'UK',          'Net 30', 'Pending', DATEADD('DAY',  -4,  CURRENT_TIMESTAMP)),
    ('S-0007', 'Fjord Chemicals AS',       'Chemicals',     'Silje Berg',       'silje.berg@fjordchem.no',       'Bergen',     'Norway',      'Net 45', 'Blocked', DATEADD('DAY',  -30, CURRENT_TIMESTAMP)),
    ('S-0008', 'Iberia Textiles SL',       'Textiles',      'Lucia Navarro',    'lucia@iberia-textiles.es',      'Valencia',   'Spain',       'Net 30', 'Active',  DATEADD('DAY',  -6,  CURRENT_TIMESTAMP)),
    ('S-0009', 'Danube Machinery Kft.',    'Machinery',     'Balazs Toth',      'b.toth@danube-machinery.hu',    'Gyor',       'Hungary',     'Net 60', 'Active',  DATEADD('DAY',  -12, CURRENT_TIMESTAMP)),
    ('S-0010', 'Helvetia Precision AG',    'Components',    'Rolf Keller',      'rolf.keller@helvetia-prec.ch',  'Winterthur', 'Switzerland', 'Net 30', 'Active',  DATEADD('HOUR', -7,  CURRENT_TIMESTAMP)),
    ('S-0011', 'Baltic Plastics OU',       'Raw materials', 'Mart Sepp',        'mart@balticplastics.ee',        'Tallinn',    'Estonia',     'Net 30', 'On hold', DATEADD('DAY',  -15, CURRENT_TIMESTAMP)),
    ('S-0012', 'Alpine Office Supply GmbH','Office',        'Sandra Gruber',    's.gruber@alpine-office.at',     'Graz',       'Austria',     'Net 14', 'Pending', DATEADD('DAY',  -1,  CURRENT_TIMESTAMP));
