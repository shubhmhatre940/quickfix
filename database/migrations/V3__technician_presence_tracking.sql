-- =============================================================================
-- QuickFix V3 Technician Portal, Presence State Machine & PostGIS Location Schema
-- Plan V2.0 Sections 3.2, 3.3, 4, 11.1, 11.2, 13.3, Appendix A.1–A.2
-- Governance: UUID PKs, TIMESTAMPTZ, PostGIS GEOGRAPHY(POINT, 4326), zero raw KYC blobs in DB.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Versioned Tracking & Presence Policy Configuration (Admin-Configurable)
--    Seeds FD-05 (PORTAL_ONLY), FD-06 (30s wait / 10s en route / 45s stale),
--    2h online session expiry, raw location retention, and placeholder terms version.
-- -----------------------------------------------------------------------------
CREATE TABLE tracking_presence_policy_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version INTEGER NOT NULL CHECK (version >= 1),
    tracking_model VARCHAR(30) NOT NULL DEFAULT 'PORTAL_ONLY'
        CHECK (tracking_model IN ('PORTAL_ONLY')),
    waiting_interval_seconds INTEGER NOT NULL CHECK (waiting_interval_seconds >= 5 AND waiting_interval_seconds <= 300),
    en_route_interval_seconds INTEGER NOT NULL CHECK (en_route_interval_seconds >= 3 AND en_route_interval_seconds <= 120),
    stale_threshold_seconds INTEGER NOT NULL CHECK (stale_threshold_seconds >= 15 AND stale_threshold_seconds <= 600),
    degraded_accuracy_meters INTEGER NOT NULL CHECK (degraded_accuracy_meters >= 10 AND degraded_accuracy_meters <= 1000),
    max_acceptable_accuracy_meters INTEGER NOT NULL
        CHECK (max_acceptable_accuracy_meters >= degraded_accuracy_meters AND max_acceptable_accuracy_meters <= 5000),
    max_timestamp_age_seconds INTEGER NOT NULL CHECK (max_timestamp_age_seconds >= 10 AND max_timestamp_age_seconds <= 900),
    max_future_skew_seconds INTEGER NOT NULL CHECK (max_future_skew_seconds >= 0 AND max_future_skew_seconds <= 120),
    min_update_interval_seconds INTEGER NOT NULL CHECK (min_update_interval_seconds >= 1 AND min_update_interval_seconds <= 60),
    min_movement_meters INTEGER NOT NULL CHECK (min_movement_meters >= 0 AND min_movement_meters <= 500),
    online_session_duration_minutes INTEGER NOT NULL
        CHECK (online_session_duration_minutes >= 15 AND online_session_duration_minutes <= 720),
    raw_location_retention_days INTEGER NOT NULL
        CHECK (raw_location_retention_days >= 1 AND raw_location_retention_days <= 365),
    current_agreement_version VARCHAR(60) NOT NULL,
    agreement_is_placeholder BOOLEAN NOT NULL DEFAULT TRUE,
    effective_from TIMESTAMPTZ NOT NULL,
    effective_to TIMESTAMPTZ,
    approval_status VARCHAR(30) NOT NULL DEFAULT 'APPROVED'
        CHECK (approval_status IN ('APPROVED', 'PENDING_SECOND_APPROVAL', 'REJECTED')),
    requires_second_approver BOOLEAN NOT NULL DEFAULT FALSE,
    approved_by UUID REFERENCES users(id),
    approved_at TIMESTAMPTZ,
    change_reason TEXT NOT NULL CHECK (length(trim(change_reason)) >= 3),
    changed_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT tracking_policy_effective_window_chk CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX tracking_presence_policy_lookup_idx
    ON tracking_presence_policy_configs (approval_status, effective_from DESC, version DESC);

-- -----------------------------------------------------------------------------
-- 2. Technicians Profile & Verification State
-- -----------------------------------------------------------------------------
CREATE TABLE technicians (
    user_id UUID PRIMARY KEY REFERENCES users(id),
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (verification_status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    active_status BOOLEAN NOT NULL DEFAULT FALSE,
    experience_years INTEGER NOT NULL DEFAULT 0 CHECK (experience_years >= 0 AND experience_years <= 60),
    bio TEXT,
    preferred_language VARCHAR(10) NOT NULL DEFAULT 'en'
        CHECK (preferred_language IN ('en', 'hi', 'mr')),
    spoken_languages VARCHAR(60) NOT NULL DEFAULT 'en',
    emergency_contact_name VARCHAR(120),
    emergency_contact_phone VARCHAR(20),
    agreement_version VARCHAR(60),
    agreement_accepted_at TIMESTAMPTZ,
    verification_reason TEXT,
    verified_by UUID REFERENCES users(id),
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX technicians_verification_active_idx
    ON technicians (verification_status, active_status);

-- -----------------------------------------------------------------------------
-- 3. Technician Skills (Linked to Catalogue Services)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_skills (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    service_id UUID NOT NULL REFERENCES services(id),
    skill_level VARCHAR(30) NOT NULL DEFAULT 'STANDARD'
        CHECK (skill_level IN ('APPRENTICE', 'STANDARD', 'SENIOR')),
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    verified_by UUID REFERENCES users(id),
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT technician_skills_unique UNIQUE (technician_id, service_id)
);

CREATE INDEX technician_skills_tech_idx ON technician_skills (technician_id, verified);

-- -----------------------------------------------------------------------------
-- 4. Technician Service Areas
-- -----------------------------------------------------------------------------
CREATE TABLE technician_service_areas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    service_area_id UUID NOT NULL REFERENCES service_areas(id),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    priority INTEGER NOT NULL DEFAULT 1 CHECK (priority >= 1),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT technician_service_areas_unique UNIQUE (technician_id, service_area_id)
);

CREATE INDEX technician_service_areas_tech_idx
    ON technician_service_areas (technician_id, active, priority);

-- -----------------------------------------------------------------------------
-- 5. Versioned Technician Terms Acceptance Records (Append-Only Audit Trail)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_terms_acceptances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    agreement_version VARCHAR(60) NOT NULL,
    is_placeholder_agreement BOOLEAN NOT NULL DEFAULT TRUE,
    accepted_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    source_ip VARCHAR(64),
    user_agent VARCHAR(255),
    CONSTRAINT technician_terms_unique_version UNIQUE (technician_id, agreement_version)
);

CREATE INDEX technician_terms_tech_idx
    ON technician_terms_acceptances (technician_id, accepted_at DESC);

-- -----------------------------------------------------------------------------
-- 6. Technician Private Document References (Files Stored in Private Object Storage)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    document_type VARCHAR(40) NOT NULL
        CHECK (document_type IN ('GOVERNMENT_ID', 'ADDRESS_PROOF', 'SKILL_CERTIFICATE', 'PROFILE_PHOTO', 'OTHER')),
    storage_key VARCHAR(255) NOT NULL UNIQUE,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL CHECK (size_bytes > 0),
    sha256_checksum VARCHAR(64) NOT NULL,
    review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    review_note TEXT,
    reviewed_by UUID REFERENCES users(id),
    reviewed_at TIMESTAMPTZ,
    is_synthetic_test_file BOOLEAN NOT NULL DEFAULT TRUE,
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX technician_documents_tech_idx
    ON technician_documents (technician_id, uploaded_at DESC);

-- -----------------------------------------------------------------------------
-- 7. Technician Current Presence & Latest Position (Separate from Append-Only Snapshots)
--    States follow Plan V2.0 Appendix A.1 (Presence) and Appendix A.2 (Location).
-- -----------------------------------------------------------------------------
CREATE TABLE technician_presence (
    technician_id UUID PRIMARY KEY REFERENCES technicians(user_id),
    is_online BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'OFFLINE'
        CHECK (status IN (
            'OFFLINE',
            'LOGIN_PENDING',
            'WAITING_FOR_LOCATION',
            'AVAILABLE',
            'BUSY',
            'PAUSED',
            'LOCATION_STALE',
            'SUSPENDED'
        )),
    location_state VARCHAR(30) NOT NULL DEFAULT 'STOPPED'
        CHECK (location_state IN (
            'LIVE',
            'DEGRADED',
            'STALE',
            'PERMISSION_DENIED',
            'GPS_UNAVAILABLE',
            'STOPPED'
        )),
    location_sharing_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    location_mode VARCHAR(20) NOT NULL DEFAULT 'WAITING'
        CHECK (location_mode IN ('WAITING', 'EN_ROUTE', 'ARRIVED')),
    session_id UUID,
    online_since TIMESTAMPTZ,
    online_until TIMESTAMPTZ,
    last_seen_at TIMESTAMPTZ,
    latest_location GEOGRAPHY(POINT, 4326),
    latest_accuracy_m REAL,
    latest_location_source VARCHAR(30),
    latest_location_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX technician_presence_location_gix
    ON technician_presence USING GIST (latest_location);
CREATE INDEX technician_presence_online_status_idx
    ON technician_presence (is_online, status, online_until);

-- -----------------------------------------------------------------------------
-- 8. Append-Only Technician Location Snapshots (Plan V2.0 Section 11.2)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_location_snapshots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    session_id UUID,
    location GEOGRAPHY(POINT, 4326) NOT NULL,
    accuracy_m REAL,
    source VARCHAR(30) NOT NULL,
    location_mode VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    request_context_id UUID,
    recorded_at TIMESTAMPTZ NOT NULL,
    ingested_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX technician_location_gix
    ON technician_location_snapshots USING GIST (location);
CREATE INDEX technician_location_latest_idx
    ON technician_location_snapshots (technician_id, recorded_at DESC);
CREATE INDEX technician_location_retention_idx
    ON technician_location_snapshots (recorded_at);

-- -----------------------------------------------------------------------------
-- 9. Technician Portal Support Reports (Section 4.2 Support Screen)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_support_tickets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    category VARCHAR(40) NOT NULL
        CHECK (category IN ('LOCATION_ISSUE', 'CUSTOMER_DISPUTE', 'PAYMENT_MISMATCH', 'SAFETY_CONCERN', 'AVAILABILITY_PROBLEM', 'OTHER')),
    description TEXT NOT NULL CHECK (length(trim(description)) >= 5),
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN'
        CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX technician_support_tickets_tech_idx
    ON technician_support_tickets (technician_id, created_at DESC);
