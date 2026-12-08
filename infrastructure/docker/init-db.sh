#!/bin/sh
set -eu

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_DB" \
  -v migrator_password="$POSTGRES_MIGRATION_PASSWORD" \
  -v app_password="$POSTGRES_APP_PASSWORD" \
  -v readonly_password="$POSTGRES_READONLY_PASSWORD" \
  -v backup_password="$POSTGRES_BACKUP_PASSWORD" \
  -f /quickfix-sql/roles.sql
