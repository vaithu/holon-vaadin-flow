-- Payroll runs seed (see spring.sql.init.data-locations). Figures match the approved timesheets in timesheet-data.sql:
-- last week Elena 38 h x 60 = 2280.00; two weeks ago Maria 40 h x 75 + Elena 36 h x 60 = 5160.00.
INSERT INTO crm_payroll_run (number, period_start, status, employees, total_hours, gross_pay, last_activity) VALUES
    ('PR-2026-0002', DATEADD('DAY', -7 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE),  'Draft', 1, 38.00, 2280.00, DATEADD('HOUR', -5, CURRENT_TIMESTAMP)),
    ('PR-2026-0001', DATEADD('DAY', -14 - (ISO_DAY_OF_WEEK(CURRENT_DATE) - 1), CURRENT_DATE), 'Paid',  2, 76.00, 5160.00, DATEADD('DAY', -6, CURRENT_TIMESTAMP));
