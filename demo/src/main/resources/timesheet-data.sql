-- Timesheets seed (see spring.sql.init.data-locations). Week starts are Mondays relative to today.
INSERT INTO crm_timesheet (number, employee_name, week_start, status, total_hours, approver, notes, last_activity) VALUES
    ('TS-2026-1008', 'Elena Lindqvist', DATEADD('DAY', 0 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE),   'Draft',     24.00, NULL,           'Current week, still entering.', DATEADD('HOUR', -2, CURRENT_TIMESTAMP)),
    ('TS-2026-1007', 'Maria Schmidt',   DATEADD('DAY', -7 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE),  'Submitted', 40.00, NULL,           'Waiting for approval.', DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
    ('TS-2026-1006', 'Tomas Brandt',    DATEADD('DAY', -7 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE),  'Submitted', 42.50, NULL,           'Overtime on the Helix rollout.', DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
    ('TS-2026-1005', 'Elena Lindqvist', DATEADD('DAY', -7 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE),  'Approved',  38.00, 'Maria Schmidt', NULL, DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
    ('TS-2026-1004', 'Maria Schmidt',   DATEADD('DAY', -14 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE), 'Approved',  40.00, 'Tomas Brandt',  NULL, DATEADD('DAY', -9, CURRENT_TIMESTAMP)),
    ('TS-2026-1003', 'Tomas Brandt',    DATEADD('DAY', -14 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE), 'Rejected',  45.00, 'Maria Schmidt', 'Hours on Friday exceed the booked project budget.', DATEADD('DAY', -8, CURRENT_TIMESTAMP)),
    ('TS-2026-1002', 'Elena Lindqvist', DATEADD('DAY', -14 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE), 'Approved',  36.00, 'Maria Schmidt', NULL, DATEADD('DAY', -9, CURRENT_TIMESTAMP));

INSERT INTO crm_timesheet_entry (timesheet_number, position, project_key, d0, d1, d2, d3, d4, d5, d6) VALUES
    ('TS-2026-1008', 0, 'HLX-100', 8, 8, 4, NULL, NULL, NULL, NULL),
    ('TS-2026-1008', 1, 'INT-001', NULL, NULL, 4, NULL, NULL, NULL, NULL),
    ('TS-2026-1007', 0, 'LMN-210', 8, 8, 8, 8, 4, NULL, NULL),
    ('TS-2026-1007', 1, 'TRN-050', NULL, NULL, NULL, NULL, 4, NULL, NULL),
    ('TS-2026-1006', 0, 'HLX-100', 9, 9, 9, 8, 7.5, NULL, NULL),
    ('TS-2026-1005', 0, 'HLX-100', 8, 8, 6, 6, 4, NULL, NULL),
    ('TS-2026-1005', 1, 'SUP-300', NULL, NULL, 2, 2, 2, NULL, NULL),
    ('TS-2026-1004', 0, 'LMN-210', 8, 8, 8, 8, 8, NULL, NULL),
    ('TS-2026-1003', 0, 'HLX-100', 9, 9, 9, 9, 9, NULL, NULL),
    ('TS-2026-1002', 0, 'INT-001', 4, 4, 4, 4, 4, NULL, NULL),
    ('TS-2026-1002', 1, 'LMN-210', 4, 4, 4, 4, 4, NULL, NULL);
