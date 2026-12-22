-- =============================================================================
-- QuickFix Least-Privilege PostgreSQL Roles Bootstrap Script
-- Plan V2.0 Section 13.2 | Engineering Rules Section 2
--
-- NEVER commit real production passwords here. Pass passwords at runtime via
-- psql -v variables (see database/README.md):
--
--   psql -h 127.0.0.1 -U <superuser> -d quickfix_dev \
--     -v migrator_password="$POSTGRES_MIGRATION_PASSWORD" \
--     -v app_password="$POSTGRES_APP_PASSWORD" \
--     -v readonly_password="$POSTGRES_READONLY_PASSWORD" \
--     -v backup_password="$POSTGRES_BACKUP_PASSWORD" \
--     -f database/roles.sql
--
-- Roles provisioned:
--   1. quickfix_migrator  : Flyway migration owner (DDL on public schema)
--   2. quickfix_app       : Spring Boot runtime (least-privilege DML; append-only audit_logs)
--   3. quickfix_readonly  : Analytics read-only (excludes credentials/sessions/secrets)
--   4. quickfix_backup    : pg_dump backup reader (SELECT only, no writes or DDL)
-- =============================================================================

\set ON_ERROR_STOP on

-- Fail fast if required password variables were not passed to psql
SELECT
    CASE
        WHEN :'migrator_password' = '' OR :'migrator_password' = ':migrator_password'
            THEN pg_catalog.set_config('quickfix.missing', 'migrator_password', false)
        WHEN :'app_password' = '' OR :'app_password' = ':app_password'
            THEN pg_catalog.set_config('quickfix.missing', 'app_password', false)
        WHEN :'readonly_password' = '' OR :'readonly_password' = ':readonly_password'
            THEN pg_catalog.set_config('quickfix.missing', 'readonly_password', false)
        WHEN :'backup_password' = '' OR :'backup_password' = ':backup_password'
            THEN pg_catalog.set_config('quickfix.missing', 'backup_password', false)
        ELSE 'ok'
    END AS _check_vars;

DO $$
DECLARE
    missing_var TEXT := current_setting('quickfix.missing', true);
BEGIN
    IF missing_var IS NOT NULL AND missing_var <> '' THEN
        RAISE EXCEPTION 'Missing required psql variable: %. Pass via -v %=...', missing_var, missing_var;
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 1. Create or update roles (no SUPERUSER, no CREATEDB, no CREATEROLE)
-- -----------------------------------------------------------------------------
SELECT format('CREATE ROLE quickfix_migrator LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT PASSWORD %L', :'migrator_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'quickfix_migrator') \gexec
SELECT format('ALTER ROLE quickfix_migrator WITH LOGIN PASSWORD %L', :'migrator_password') \gexec

SELECT format('CREATE ROLE quickfix_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT PASSWORD %L', :'app_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'quickfix_app') \gexec
SELECT format('ALTER ROLE quickfix_app WITH LOGIN PASSWORD %L', :'app_password') \gexec

SELECT format('CREATE ROLE quickfix_readonly LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT PASSWORD %L', :'readonly_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'quickfix_readonly') \gexec
SELECT format('ALTER ROLE quickfix_readonly WITH LOGIN PASSWORD %L', :'readonly_password') \gexec

SELECT format('CREATE ROLE quickfix_backup LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT PASSWORD %L', :'backup_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'quickfix_backup') \gexec
SELECT format('ALTER ROLE quickfix_backup WITH LOGIN PASSWORD %L', :'backup_password') \gexec

-- Ensure required extensions exist (must be installed by superuser prior to Flyway non-superuser run)
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- -----------------------------------------------------------------------------
-- 2. Harden PUBLIC default privileges
-- -----------------------------------------------------------------------------
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', current_database()) \gexec

SELECT format('GRANT CONNECT ON DATABASE %I TO quickfix_migrator, quickfix_app, quickfix_readonly, quickfix_backup', current_database()) \gexec

-- -----------------------------------------------------------------------------
-- 3. Migration Owner Role (quickfix_migrator)
-- -----------------------------------------------------------------------------
GRANT USAGE, CREATE ON SCHEMA public TO quickfix_migrator;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO quickfix_migrator;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO quickfix_migrator;

-- -----------------------------------------------------------------------------
-- 4. Application Runtime Role (quickfix_app — Least Privilege)
-- -----------------------------------------------------------------------------
GRANT USAGE ON SCHEMA public TO quickfix_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO quickfix_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO quickfix_app;

-- Default privileges for future tables created by quickfix_migrator via Flyway
ALTER DEFAULT PRIVILEGES FOR ROLE quickfix_migrator IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO quickfix_app;
ALTER DEFAULT PRIVILEGES FOR ROLE quickfix_migrator IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO quickfix_app;

-- Enforce append-only audit_logs for runtime role (if table already migrated)
DO $$
BEGIN
    IF to_regclass('public.audit_logs') IS NOT NULL THEN
        REVOKE UPDATE, DELETE, TRUNCATE ON TABLE public.audit_logs FROM quickfix_app;
        GRANT SELECT, INSERT ON TABLE public.audit_logs TO quickfix_app;
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 5. Read-Only Analytics Role (quickfix_readonly — Excludes Credentials & Secrets)
-- -----------------------------------------------------------------------------
GRANT USAGE ON SCHEMA public TO quickfix_readonly;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO quickfix_readonly;

ALTER DEFAULT PRIVILEGES FOR ROLE quickfix_migrator IN SCHEMA public
    GRANT SELECT ON TABLES TO quickfix_readonly;

-- Explicitly block access to credential, session, and secret columns when present
DO $$
BEGIN
    IF to_regclass('public.technician_credentials') IS NOT NULL THEN
        REVOKE ALL ON TABLE public.technician_credentials FROM quickfix_readonly;
    END IF;
    IF to_regclass('public.auth_sessions') IS NOT NULL THEN
        REVOKE ALL ON TABLE public.auth_sessions FROM quickfix_readonly;
    END IF;
    IF to_regclass('public.customer_addresses') IS NOT NULL THEN
        REVOKE ALL ON TABLE public.customer_addresses FROM quickfix_readonly;
    END IF;
    IF to_regclass('public.technician_documents') IS NOT NULL THEN
        REVOKE ALL ON TABLE public.technician_documents FROM quickfix_readonly;
    END IF;
    IF to_regclass('public.customer_tracking_tokens') IS NOT NULL THEN
        REVOKE ALL ON TABLE public.customer_tracking_tokens FROM quickfix_readonly;
    END IF;
    IF to_regclass('public.users') IS NOT NULL THEN
        REVOKE SELECT ON TABLE public.users FROM quickfix_readonly;
        GRANT SELECT (id, role_code, account_status, mfa_enabled, created_at, updated_at)
            ON TABLE public.users TO quickfix_readonly;
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 6. Backup Role (quickfix_backup — Read-Only pg_dump Access, Zero Writes)
-- -----------------------------------------------------------------------------
GRANT USAGE ON SCHEMA public TO quickfix_backup;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO quickfix_backup;
GRANT SELECT ON ALL SEQUENCES IN SCHEMA public TO quickfix_backup;

ALTER DEFAULT PRIVILEGES FOR ROLE quickfix_migrator IN SCHEMA public
    GRANT SELECT ON TABLES TO quickfix_backup;
ALTER DEFAULT PRIVILEGES FOR ROLE quickfix_migrator IN SCHEMA public
    GRANT SELECT ON SEQUENCES TO quickfix_backup;
