-- Monitoring access for the application database (spec §13: separate monitoring credentials).
-- Executed by 10-monitoring.sh with psql variables monitor_user and monitor_password.
-- pg_stat_statements requires shared_preload_libraries=pg_stat_statements on the server.
CREATE EXTENSION IF NOT EXISTS pg_stat_statements;

CREATE ROLE :"monitor_user" LOGIN PASSWORD :'monitor_password' CONNECTION LIMIT 5;
-- pg_monitor grants read access to statistics views only; no access to application tables.
GRANT pg_monitor TO :"monitor_user";
