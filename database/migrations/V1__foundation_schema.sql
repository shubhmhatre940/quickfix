-- =============================================================================
-- QuickFix V1 Foundation Schema (PostgreSQL + PostGIS)
-- Plan V2.0 Sections 11 & 13 | Engineering Rules: UUID PKs, TIMESTAMPTZ, no float money
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- -----------------------------------------------------------------------------
-- 1. Roles (Plan V2.0 Section 9.4 & Phase 1 RBAC Foundation)
-- -----------------------------------------------------------------------------
CREATE TABLE roles (
    code VARCHAR(40) PRIMARY KEY,
    description TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO roles (code, description) VALUES
    ('SUPER_ADMIN', 'Full configuration, roles, commission, cancellation, visiting fees, financial adjustments, security settings'),
    ('OPERATIONS_ADMIN', 'Technician verification, service zones, dispatch, live operations, booking support, reassignments'),
    ('FINANCE_ADMIN', 'Direct payment reconciliation, weekly statements, remittance verification, authorised financial adjustments'),
    ('SUPPORT_AGENT', 'Scoped customer/booking support, complaints, and warranty claims'),
    ('READ_ONLY_ANALYST', 'Optional/deferred aggregated metrics role without personal addresses or KYC documents'),
    ('TECHNICIAN', 'Technician portal account for profile, presence, location, offers, jobs, and weekly dues'),
    ('CUSTOMER', 'WhatsApp customer identity for service requests, quotes, direct payment confirmation, and tracking');

-- -----------------------------------------------------------------------------
-- 2. Users (Base Identity Table — Admin, Technician, Customer)
-- -----------------------------------------------------------------------------
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone_e164 VARCHAR(20) UNIQUE,
    email VARCHAR(255) UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    role_code VARCHAR(40) NOT NULL REFERENCES roles(code),
    account_status VARCHAR(30) NOT NULL
        CHECK (account_status IN ('PENDING_VERIFICATION', 'ACTIVE', 'SUSPENDED', 'DISABLED')),
    password_hash VARCHAR(255),
    totp_secret_encrypted TEXT,
    mfa_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    failed_login_attempts INTEGER NOT NULL DEFAULT 0 CHECK (failed_login_attempts >= 0),
    locked_until TIMESTAMPTZ,
    last_login_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT users_identifier_present CHECK (phone_e164 IS NOT NULL OR email IS NOT NULL)
);

CREATE INDEX users_role_status_idx ON users (role_code, account_status);

-- -----------------------------------------------------------------------------
-- 3. Technician Credentials (Separate Credential Store per Plan V2.0 Section 11.1)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_credentials (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    auth_method VARCHAR(30) NOT NULL DEFAULT 'PASSWORD'
        CHECK (auth_method IN ('PASSWORD', 'OTP_PASSWORD')),
    password_hash VARCHAR(255) NOT NULL,
    failed_login_attempts INTEGER NOT NULL DEFAULT 0 CHECK (failed_login_attempts >= 0),
    locked_until TIMESTAMPTZ,
    password_changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_login_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- -----------------------------------------------------------------------------
-- 4. Auth Sessions (Channel-Isolated Rotating Refresh Tokens — SHA-256 Hash Only)
-- -----------------------------------------------------------------------------
CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_family_id UUID NOT NULL,
    channel VARCHAR(20) NOT NULL CHECK (channel IN ('ADMIN', 'TECHNICIAN')),
    refresh_token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    replaced_by_session_id UUID REFERENCES auth_sessions(id),
    client_ip VARCHAR(64),
    user_agent VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX auth_sessions_user_channel_idx ON auth_sessions (user_id, channel);
CREATE INDEX auth_sessions_family_idx ON auth_sessions (token_family_id);
CREATE INDEX auth_sessions_expires_idx ON auth_sessions (expires_at);

-- -----------------------------------------------------------------------------
-- 5. Audit Logs (Append-Only Security, Config & Financial Audit Trail)
-- -----------------------------------------------------------------------------
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_user_id UUID REFERENCES users(id),
    actor_role VARCHAR(40) NOT NULL,
    action VARCHAR(100) NOT NULL,
    object_type VARCHAR(80) NOT NULL,
    object_id VARCHAR(100),
    before_state JSONB,
    after_state JSONB,
    reason TEXT,
    correlation_id VARCHAR(64),
    source_ip VARCHAR(64),
    session_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX audit_logs_created_at_idx ON audit_logs (created_at DESC);
CREATE INDEX audit_logs_actor_idx ON audit_logs (actor_user_id, created_at DESC);
CREATE INDEX audit_logs_object_idx ON audit_logs (object_type, object_id);
CREATE INDEX audit_logs_action_idx ON audit_logs (action);

-- -----------------------------------------------------------------------------
-- 6. Platform Runtime Flags (Seeded Admin-Configurable Foundation Defaults)
--    Ref: docs/decision-register.md (FD-01, FD-03, FD-15) & docs/go-live-blockers.md
-- -----------------------------------------------------------------------------
CREATE TABLE platform_runtime_flags (
    flag_key VARCHAR(80) PRIMARY KEY,
    flag_value JSONB NOT NULL,
    description TEXT NOT NULL,
    updated_by UUID REFERENCES users(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO platform_runtime_flags (flag_key, flag_value, description) VALUES
    ('test_mode_banner_enabled', 'true'::jsonb, 'Display mandatory TEST MODE / PLACEHOLDER notice until docs/go-live-blockers.md items are resolved (FD-15).'),
    ('platform_timezone', '"Asia/Kolkata"'::jsonb, 'Default platform time zone seeded from docs/decision-register.md FD-01 (admin-configurable).'),
    ('supported_languages', '["en", "hi", "mr"]'::jsonb, 'Default supported languages seeded from docs/decision-register.md FD-03 (admin-configurable).');
