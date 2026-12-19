-- Metrics produced by the browser worker (real Playwright browsers). browser_lcp and browser_step_duration exist
-- since V2. Browser workers post aggregates with scope worker:<name> and worker:<name>/step:<step name>.
INSERT INTO metric_definition (metric_key, source, kind, unit, higher_is_better, description) VALUES
    ('browser_iterations',          'browser', 'counter', 'count', TRUE,  'Completed browser journeys'),
    ('browser_workflow_ok',         'browser', 'rate',    'ratio', TRUE,  'Share of browser journeys that completed every step'),
    ('browser_iteration_duration',  'browser', 'trend',   'ms',    FALSE, 'Duration of one browser journey including think time'),
    ('browser_navigation_ttfb',     'browser', 'trend',   'ms',    FALSE, 'Time to first byte of full page loads'),
    ('browser_dom_content_loaded',  'browser', 'trend',   'ms',    FALSE, 'DOMContentLoaded of full page loads'),
    ('browser_load',                'browser', 'trend',   'ms',    FALSE, 'Load event of full page loads'),
    ('browser_fcp',                 'browser', 'trend',   'ms',    FALSE, 'First Contentful Paint'),
    ('browser_vaadin_roundtrip',    'browser', 'trend',   'ms',    FALSE, 'Vaadin UIDL round trip as seen by the browser'),
    ('browser_js_heap_used',        'browser', 'trend',   'bytes', FALSE, 'JavaScript heap in use at the end of a journey'),
    ('browser_console_errors',      'browser', 'counter', 'count', FALSE, 'Console errors logged by the application'),
    ('browser_page_errors',         'browser', 'counter', 'count', FALSE, 'Uncaught JavaScript exceptions'),
    ('browser_failed_requests',     'browser', 'counter', 'count', FALSE, 'Failed requests and HTTP 5xx responses'),
    ('browser_users',               'browser', 'gauge',   'count', TRUE,  'Concurrent real browser users');