-- Sample data for demos. Everything here is made up: the people, the emails (example.com),
-- the serial numbers, and the vendors (Microsoft's fictional sample company names).
-- Dates are relative to today so the "expiring soon" report always has something to show.

INSERT INTO employee (employee_id, first_name, last_name, email, department, active) VALUES
    (1, 'Avery',  'Collins',   'avery.collins@example.com',   'Finance',     1),
    (2, 'Jordan', 'Reyes',     'jordan.reyes@example.com',    'Sales',       1),
    (3, 'Priya',  'Natarajan', 'priya.natarajan@example.com', 'Engineering', 1),
    (4, 'Marcus', 'Bell',      'marcus.bell@example.com',     'Operations',  1),
    (5, 'Lena',   'Fischer',   'lena.fischer@example.com',    'HR',          1),
    (6, 'Sam',    'Okafor',    'sam.okafor@example.com',      'IT',          1),
    (7, 'Taylor', 'Kim',       'taylor.kim@example.com',      'Engineering', 1),
    (8, 'Diego',  'Alvarez',   'diego.alvarez@example.com',   'Sales',       0);

INSERT INTO asset (asset_id, asset_tag, asset_type, make, model, serial_number, status, purchase_date, warranty_end) VALUES
    (1,  'IT-1001', 'LAPTOP',  'Contoso',   'ProBook 14 G3',      'CTS-7Q2K9A', 'ASSIGNED',  date('now', 'localtime', '-1074 days'), date('now', 'localtime', '+6 days')),
    (2,  'IT-1002', 'LAPTOP',  'Contoso',   'ProBook 14 G3',      'CTS-7Q2L1C', 'ASSIGNED',  date('now', 'localtime', '-1060 days'), date('now', 'localtime', '+18 days')),
    (3,  'IT-1003', 'LAPTOP',  'Contoso',   'ProBook 16 G4',      'CTS-8M4T0D', 'ASSIGNED',  date('now', 'localtime', '-400 days'),  date('now', 'localtime', '+695 days')),
    (4,  'IT-1004', 'LAPTOP',  'Contoso',   'ProBook 16 G4',      'CTS-8M4T2F', 'IN_STOCK',  date('now', 'localtime', '-390 days'),  date('now', 'localtime', '+705 days')),
    (5,  'IT-1005', 'DESKTOP', 'Adatum',    'WorkCenter 7',       'ADT-55190X', 'ASSIGNED',  date('now', 'localtime', '-1120 days'), date('now', 'localtime', '+27 days')),
    (6,  'IT-1006', 'DESKTOP', 'Adatum',    'WorkCenter 7',       'ADT-55191Y', 'IN_REPAIR', date('now', 'localtime', '-1120 days'), date('now', 'localtime', '-10 days')),
    (7,  'IT-1007', 'MONITOR', 'Fabrikam',  'ViewLine 27',        'FBK-27A0091', 'ASSIGNED', date('now', 'localtime', '-700 days'),  date('now', 'localtime', '+395 days')),
    (8,  'IT-1008', 'MONITOR', 'Fabrikam',  'ViewLine 27',        'FBK-27A0092', 'IN_STOCK', date('now', 'localtime', '-700 days'),  date('now', 'localtime', '+395 days')),
    (9,  'IT-1009', 'PHONE',   'Tailspin',  'Desk Phone 300',     'TSP-300-4410', 'ASSIGNED', date('now', 'localtime', '-1800 days'), NULL),
    (10, 'IT-1010', 'PRINTER', 'Litware',   'LaserJet Office 4',  'LTW-LJ4-0007', 'IN_STOCK', date('now', 'localtime', '-1450 days'), date('now', 'localtime', '+45 days')),
    (11, 'IT-1011', 'NETWORK', 'Northwind', 'Switch 24P',         'NWD-SW24-118', 'IN_STOCK', date('now', 'localtime', '-900 days'),  date('now', 'localtime', '+12 days')),
    (12, 'IT-1012', 'LAPTOP',  'Contoso',   'ProBook 13 G1',      'CTS-1A9Z3B', 'RETIRED',   date('now', 'localtime', '-2100 days'), date('now', 'localtime', '+9 days')),
    (13, 'IT-1013', 'NETWORK', 'Northwind', 'Wireless AP 6',      'NWD-AP6-2205', 'IN_STOCK', date('now', 'localtime', '-200 days'),  date('now', 'localtime', '+530 days')),
    (14, 'IT-1014', 'LAPTOP',  'Contoso',   'ProBook 14 G3',      'CTS-7Q2M8E', 'ASSIGNED',  date('now', 'localtime', '-1050 days'), date('now', 'localtime', '+40 days'));

-- open assignments match the ASSIGNED assets above; the returned ones are history
INSERT INTO assignment (asset_id, employee_id, checked_out_at, returned_at, note) VALUES
    (1,  1, datetime('now', 'localtime', '-1070 days'), NULL, 'New hire setup'),
    (2,  2, datetime('now', 'localtime', '-1055 days'), NULL, NULL),
    (3,  3, datetime('now', 'localtime', '-395 days'),  NULL, 'Replaced IT-1012'),
    (5,  4, datetime('now', 'localtime', '-1115 days'), NULL, 'Shipping desk PC'),
    (7,  3, datetime('now', 'localtime', '-690 days'),  NULL, 'Second monitor'),
    (9,  5, datetime('now', 'localtime', '-1790 days'), NULL, NULL),
    (14, 7, datetime('now', 'localtime', '-300 days'),  NULL, NULL),
    (12, 3, datetime('now', 'localtime', '-2095 days'), datetime('now', 'localtime', '-396 days'), 'Old laptop, swapped for IT-1003'),
    (14, 8, datetime('now', 'localtime', '-1045 days'), datetime('now', 'localtime', '-320 days'), 'Returned when Diego left'),
    (6,  6, datetime('now', 'localtime', '-1110 days'), datetime('now', 'localtime', '-4 days'),   'Pulled for repair');

INSERT INTO ticket (asset_id, reporter_id, title, priority, status, notes, resolution, opened_at, closed_at) VALUES
    (6,  6, 'Desktop will not POST after power outage', 'HIGH', 'IN_PROGRESS',
        '[' || strftime('%Y-%m-%d %H:%M', 'now', 'localtime', '-3 days') || '] Power supply fan not spinning. Replacement PSU ordered.', NULL,
        datetime('now', 'localtime', '-4 days'), NULL),
    (1,  1, 'Battery drains in under two hours', 'MEDIUM', 'OPEN', '', NULL,
        datetime('now', 'localtime', '-2 days'), NULL),
    (11, 6, 'Port 14 flapping on the closet switch', 'CRITICAL', 'OPEN', '', NULL,
        datetime('now', 'localtime', '-5 hours'), NULL),
    (9,  5, 'Desk phone shows "No Service" every morning', 'LOW', 'OPEN', '', NULL,
        datetime('now', 'localtime', '-9 days'), NULL),
    (2,  2, 'VPN client crashes on login', 'HIGH', 'CLOSED', '', 'Reinstalled VPN client and cleared the cached profile.',
        datetime('now', 'localtime', '-30 days'), datetime('now', 'localtime', '-29 days', '-18 hours')),
    (3,  3, 'Docking station not detecting second monitor', 'MEDIUM', 'CLOSED', '', 'Updated dock firmware to the latest version.',
        datetime('now', 'localtime', '-21 days'), datetime('now', 'localtime', '-19 days')),
    (5,  4, 'Label printer driver missing after update', 'LOW', 'CLOSED', '', 'Reinstalled the driver from the vendor package.',
        datetime('now', 'localtime', '-15 days'), datetime('now', 'localtime', '-11 days')),
    (7,  3, 'Monitor flickers at 144 Hz', 'LOW', 'CLOSED', '', 'Swapped the DisplayPort cable. Flicker gone.',
        datetime('now', 'localtime', '-12 days'), datetime('now', 'localtime', '-10 days', '-6 hours')),
    (14, 7, 'Laptop overheating during builds', 'CRITICAL', 'CLOSED', '', 'Cleaned fans and replaced thermal paste.',
        datetime('now', 'localtime', '-8 days'), datetime('now', 'localtime', '-7 days', '-20 hours'));
