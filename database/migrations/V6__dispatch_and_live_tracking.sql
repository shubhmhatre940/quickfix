-- =============================================================================
-- Flyway Migration V6: Dispatch Engine, Atomic Acceptance & Live Tracking
-- Plan V2.0 Sections 4.3, 4.4, 6, 11, 12.1–12.3, 14, Appendix A
-- Binding Decisions: FD-12, FD-17, FD-18, FD-19
-- Governance: UUID PKs, TIMESTAMPTZ, integer paise/meters/ratings (no float money).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Dispatch Policy: Admin-Configurable Non-Fresh GPS Offer Flag (FD-18)
-- -----------------------------------------------------------------------------
ALTER TABLE dispatch_policy_configs
    ADD COLUMN allow_offers_without_fresh_gps BOOLEAN NOT NULL DEFAULT FALSE;

-- -----------------------------------------------------------------------------
-- 2. Service Requests: Dispatch Lifecycle, Assignment & Wave Tracking
-- -----------------------------------------------------------------------------
ALTER TABLE service_requests
    DROP CONSTRAINT IF EXISTS chk_service_requests_status;

ALTER TABLE service_requests
    ADD CONSTRAINT chk_service_requests_status CHECK (status IN (
        'CREATED',
        'SEARCHING',
        'DISPATCHING',
        'OFFERED',
        'ASSIGNED',
        'EN_ROUTE',
        'ARRIVED',
        'QUOTE_PENDING',
        'QUOTE_APPROVED',
        'IN_PROGRESS',
        'COMPLETION_PENDING',
        'COMPLETED',
        'DISPUTED',
        'CANCELLED',
        'NO_TECHNICIAN',
        'REASSIGNING'
    ));

ALTER TABLE service_requests
    ADD COLUMN assigned_technician_id UUID REFERENCES technicians(user_id),
    ADD COLUMN assigned_at TIMESTAMPTZ,
    ADD COLUMN en_route_at TIMESTAMPTZ,
    ADD COLUMN arrived_at TIMESTAMPTZ,
    ADD COLUMN dispatch_started_at TIMESTAMPTZ,
    ADD COLUMN current_wave INTEGER NOT NULL DEFAULT 0 CHECK (current_wave >= 0),
    ADD COLUMN reassignment_count INTEGER NOT NULL DEFAULT 0 CHECK (reassignment_count >= 0),
    ADD COLUMN no_technician_at TIMESTAMPTZ,
    ADD COLUMN dispatch_policy_id UUID REFERENCES dispatch_policy_configs(id),
    ADD COLUMN dispatch_policy_version INTEGER;

CREATE INDEX idx_service_requests_dispatch_queue
    ON service_requests (status, scheduled_for, created_at ASC);
CREATE INDEX idx_service_requests_assigned_tech
    ON service_requests (assigned_technician_id, status);

-- -----------------------------------------------------------------------------
-- 3. Technicians: Optional Low-Confidence Base Location & Reliability/Fairness
--    NOTE (FD-18): base_location is ONLY a low-confidence tie-breaker when
--    permitted by policy and is NEVER treated or displayed as live GPS.
-- -----------------------------------------------------------------------------
ALTER TABLE technicians
    ADD COLUMN base_location GEOGRAPHY(POINT, 4326),
    ADD COLUMN completed_jobs_count INTEGER NOT NULL DEFAULT 0 CHECK (completed_jobs_count >= 0),
    ADD COLUMN cancelled_jobs_count INTEGER NOT NULL DEFAULT 0 CHECK (cancelled_jobs_count >= 0),
    ADD COLUMN rating_avg_x100 INTEGER NOT NULL DEFAULT 500 CHECK (rating_avg_x100 >= 0 AND rating_avg_x100 <= 500),
    ADD COLUMN last_offered_at TIMESTAMPTZ,
    ADD COLUMN last_assigned_at TIMESTAMPTZ,
    ADD COLUMN reliability_review_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN reliability_review_flagged_at TIMESTAMPTZ;

CREATE INDEX idx_technicians_base_location_gix
    ON technicians USING GIST (base_location);

-- -----------------------------------------------------------------------------
-- 4. Technician Post-Acceptance Cancellations (3 in 7 Days Opens Admin Review)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_cancellations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    service_request_id UUID NOT NULL REFERENCES service_requests(id),
    reason TEXT NOT NULL CHECK (length(trim(reason)) >= 3),
    cancelled_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_technician_cancellations_tech_time
    ON technician_cancellations (technician_id, cancelled_at DESC);

-- -----------------------------------------------------------------------------
-- 5. Dispatch Rounds (Persisted Progressive Waves — Crash & Multi-Node Safe)
-- -----------------------------------------------------------------------------
CREATE TABLE dispatch_rounds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_request_id UUID NOT NULL REFERENCES service_requests(id),
    round_number INTEGER NOT NULL CHECK (round_number >= 1),
    wave_number INTEGER NOT NULL CHECK (wave_number >= 1),
    min_radius_km INTEGER NOT NULL CHECK (min_radius_km >= 0),
    max_radius_km INTEGER NOT NULL CHECK (max_radius_km >= min_radius_km),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'ACCEPTED', 'EXPIRED', 'CANCELLED', 'EXHAUSTED')),
    dispatch_policy_id UUID REFERENCES dispatch_policy_configs(id),
    dispatch_policy_version INTEGER,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    offers_sent_count INTEGER NOT NULL DEFAULT 0 CHECK (offers_sent_count >= 0),
    CONSTRAINT uq_dispatch_rounds_req_round_wave UNIQUE (service_request_id, round_number, wave_number)
);

CREATE INDEX idx_dispatch_rounds_active_expiry
    ON dispatch_rounds (status, expires_at ASC);
CREATE INDEX idx_dispatch_rounds_request
    ON dispatch_rounds (service_request_id, round_number DESC, wave_number DESC);

-- -----------------------------------------------------------------------------
-- 6. Technician Offers (Shared Across Portal & WhatsApp Channels)
-- -----------------------------------------------------------------------------
CREATE TABLE technician_offers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    dispatch_round_id UUID NOT NULL REFERENCES dispatch_rounds(id),
    service_request_id UUID NOT NULL REFERENCES service_requests(id),
    technician_id UUID NOT NULL REFERENCES technicians(user_id),
    wave_number INTEGER NOT NULL CHECK (wave_number >= 1),
    rank_position INTEGER NOT NULL CHECK (rank_position >= 1),
    distance_meters INTEGER CHECK (distance_meters IS NULL OR distance_meters >= 0),
    used_live_gps BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'LOST', 'CANCELLED')),
    offered_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL,
    responded_at TIMESTAMPTZ,
    response_channel VARCHAR(30)
        CHECK (response_channel IS NULL OR response_channel IN ('PORTAL', 'WHATSAPP', 'ADMIN_MANUAL', 'SYSTEM')),
    decline_reason TEXT,
    CONSTRAINT uq_technician_offers_req_tech_round UNIQUE (service_request_id, technician_id, dispatch_round_id)
);

CREATE INDEX idx_technician_offers_tech_status
    ON technician_offers (technician_id, status, expires_at ASC);
CREATE INDEX idx_technician_offers_request_status
    ON technician_offers (service_request_id, status);
CREATE INDEX idx_technician_offers_pending_expiry
    ON technician_offers (status, expires_at ASC);

-- -----------------------------------------------------------------------------
-- 7. Booking-Scoped Signed Customer Tracking Tokens (SHA-256 Hash Only)
-- -----------------------------------------------------------------------------
CREATE TABLE customer_tracking_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_request_id UUID NOT NULL REFERENCES service_requests(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    revocation_reason VARCHAR(60),
    CONSTRAINT chk_tracking_token_expiry CHECK (expires_at > issued_at)
);

CREATE INDEX idx_customer_tracking_tokens_request
    ON customer_tracking_tokens (service_request_id, revoked_at, expires_at DESC);
