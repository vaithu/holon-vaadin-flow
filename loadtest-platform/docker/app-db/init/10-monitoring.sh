#!/bin/sh
# Runs once, on first initialisation of an empty app-db volume (postgres docker-entrypoint).
# Creates the read-only monitoring role used by postgres-exporter, with its password read from a Docker secret.
# The entrypoint executes this file if it is executable and sources it otherwise, so it avoids
# changing shell options or calling exit; the entrypoint already runs with "set -e".

psql -v ON_ERROR_STOP=1 \
     --username "$POSTGRES_USER" \
     --dbname "$POSTGRES_DB" \
     -v monitor_user="${APP_DB_MONITOR_USER:-crm_monitor}" \
     -v monitor_password="$(cat /run/secrets/app_db_monitor_password)" \
     -f /opt/app-db/sql/monitoring.sql
