-- =============================================================================
-- QuickFix V2 Dynamic Admin Configuration Schema
-- Plan V2.0 Sections 2, 5, 9, 11 | Engineering Rules: UUID PKs, TIMESTAMPTZ,
-- integer paise (BIGINT), basis points (INTEGER), append-only versioned policies.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Service Areas (PostGIS Geography Centroid + Pincode + Timezone)
-- -----------------------------------------------------------------------------
CREATE TABLE service_areas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(60) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    locality VARCHAR(120) NOT NULL,
    city VARCHAR(80) NOT NULL,
    state VARCHAR(80) NOT NULL,
    pincode VARCHAR(12) NOT NULL,
    timezone VARCHAR(64) NOT NULL,
    centroid GEOGRAPHY(POINT, 4326),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version INTEGER NOT NULL DEFAULT 1 CHECK (version >= 1),
    updated_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX service_areas_centroid_gix ON service_areas USING GIST (centroid);
CREATE INDEX service_areas_active_pincode_idx ON service_areas (active, pincode);

-- -----------------------------------------------------------------------------
-- 2. Service Categories, Sub-Services, Issue Types & Localised Labels
-- -----------------------------------------------------------------------------
CREATE TABLE service_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(80) NOT NULL UNIQUE,
    display_order INTEGER NOT NULL DEFAULT 1,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    icon_key VARCHAR(80),
    version INTEGER NOT NULL DEFAULT 1 CHECK (version >= 1),
    updated_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX service_categories_active_order_idx ON service_categories (active, display_order);

CREATE TABLE services (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES service_categories(id),
    slug VARCHAR(80) NOT NULL UNIQUE,
    display_order INTEGER NOT NULL DEFAULT 1,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    quote_policy VARCHAR(40) NOT NULL DEFAULT 'INSPECTION_THEN_QUOTE',
    required_skill VARCHAR(80) NOT NULL,
    referenced_by_history BOOLEAN NOT NULL DEFAULT FALSE,
    version INTEGER NOT NULL DEFAULT 1 CHECK (version >= 1),
    updated_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX services_category_active_order_idx ON services (category_id, active, display_order);

CREATE TABLE service_issue_types (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id UUID NOT NULL REFERENCES services(id),
    slug VARCHAR(100) NOT NULL UNIQUE,
    display_order INTEGER NOT NULL DEFAULT 1,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    version INTEGER NOT NULL DEFAULT 1 CHECK (version >= 1),
    updated_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX service_issue_types_service_active_idx ON service_issue_types (service_id, active, display_order);

CREATE TABLE localised_labels (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_type VARCHAR(30) NOT NULL CHECK (entity_type IN ('CATEGORY', 'SERVICE', 'ISSUE_TYPE')),
    entity_id UUID NOT NULL,
    language_code VARCHAR(10) NOT NULL CHECK (language_code IN ('en', 'hi', 'mr')),
    label_text TEXT NOT NULL,
    description TEXT,
    translation_review_status VARCHAR(20) NOT NULL
        CHECK (translation_review_status IN ('NEEDS_REVIEW', 'REVIEWED')),
    reviewed_by UUID REFERENCES users(id),
    reviewed_at TIMESTAMPTZ,
    updated_by UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT localised_labels_unique_entity_lang UNIQUE (entity_type, entity_id, language_code)
);

CREATE INDEX localised_labels_entity_idx ON localised_labels (entity_type, entity_id);
CREATE INDEX localised_labels_review_idx ON localised_labels (translation_review_status, language_code);

-- -----------------------------------------------------------------------------
-- 3. Visiting Fee Configurations (Append-Only, Effective-Dated, Integer Paise)
-- -----------------------------------------------------------------------------
CREATE TABLE service_fee_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id UUID NOT NULL REFERENCES services(id),
    area_id UUID REFERENCES service_areas(id),
    version INTEGER NOT NULL CHECK (version >= 1),
    visiting_fee_paise BIGINT NOT NULL CHECK (visiting_fee_paise >= 0),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    commissionable_flag BOOLEAN NOT NULL DEFAULT FALSE,
    visit_fee_adjustable_in_quote BOOLEAN NOT NULL DEFAULT TRUE,
    is_placeholder_fee BOOLEAN NOT NULL DEFAULT TRUE,
    display_note TEXT,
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
    CONSTRAINT service_fee_effective_window_chk CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX service_fee_configs_lookup_idx
    ON service_fee_configs (service_id, area_id, approval_status, effective_from DESC, version DESC);

-- -----------------------------------------------------------------------------
-- 4. Commission Rules (Append-Only, Effective-Dated, Basis Points, Bounds)
--    Precedence: TECHNICIAN_SERVICE -> TECHNICIAN -> SERVICE -> CATEGORY -> GLOBAL
-- -----------------------------------------------------------------------------
CREATE TABLE commission_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    scope_type VARCHAR(30) NOT NULL
        CHECK (scope_type IN ('GLOBAL', 'CATEGORY', 'SERVICE', 'TECHNICIAN', 'TECHNICIAN_SERVICE')),
    scope_category_id UUID REFERENCES service_categories(id),
    scope_service_id UUID REFERENCES services(id),
    scope_technician_id UUID REFERENCES users(id),
    version INTEGER NOT NULL CHECK (version >= 1),
    rate_bps INTEGER NOT NULL CHECK (rate_bps >= min_allowed_bps AND rate_bps <= max_allowed_bps),
    min_allowed_bps INTEGER NOT NULL DEFAULT 500 CHECK (min_allowed_bps >= 0 AND min_allowed_bps <= 10000),
    max_allowed_bps INTEGER NOT NULL DEFAULT 2500 CHECK (max_allowed_bps <= 10000 AND max_allowed_bps >= min_allowed_bps),
    repeat_rate_bps INTEGER CHECK (repeat_rate_bps IS NULL OR (repeat_rate_bps >= min_allowed_bps AND repeat_rate_bps <= max_allowed_bps)),
    include_visit_fee_in_base BOOLEAN NOT NULL DEFAULT FALSE,
    include_materials_in_base BOOLEAN NOT NULL DEFAULT FALSE,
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
    CONSTRAINT commission_effective_window_chk CHECK (effective_to IS NULL OR effective_to > effective_from),
    CONSTRAINT commission_scope_columns_chk CHECK (
        (scope_type = 'GLOBAL' AND scope_category_id IS NULL AND scope_service_id IS NULL AND scope_technician_id IS NULL)
        OR (scope_type = 'CATEGORY' AND scope_category_id IS NOT NULL AND scope_service_id IS NULL AND scope_technician_id IS NULL)
        OR (scope_type = 'SERVICE' AND scope_category_id IS NULL AND scope_service_id IS NOT NULL AND scope_technician_id IS NULL)
        OR (scope_type = 'TECHNICIAN' AND scope_category_id IS NULL AND scope_service_id IS NULL AND scope_technician_id IS NOT NULL)
        OR (scope_type = 'TECHNICIAN_SERVICE' AND scope_category_id IS NULL AND scope_service_id IS NOT NULL AND scope_technician_id IS NOT NULL)
    )
);

CREATE INDEX commission_rules_scope_lookup_idx
    ON commission_rules (scope_type, approval_status, effective_from DESC, version DESC);

-- -----------------------------------------------------------------------------
-- 5. Cancellation & No-Show Policies (Append-Only, 4 Actor Types, Disabled by Default)
-- -----------------------------------------------------------------------------
CREATE TABLE cancellation_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_type VARCHAR(30) NOT NULL
        CHECK (actor_type IN ('CUSTOMER_CANCELLATION', 'TECHNICIAN_CANCELLATION', 'TECHNICIAN_NO_SHOW', 'CUSTOMER_NO_SHOW')),
    service_id UUID REFERENCES services(id),
    area_id UUID REFERENCES service_areas(id),
    version INTEGER NOT NULL CHECK (version >= 1),
    fee_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    free_window_minutes INTEGER NOT NULL DEFAULT 0 CHECK (free_window_minutes >= 0),
    no_show_wait_minutes INTEGER NOT NULL DEFAULT 15 CHECK (no_show_wait_minutes >= 0),
    late_fee_paise BIGINT NOT NULL DEFAULT 0 CHECK (late_fee_paise >= 0),
    late_fee_bps_of_visit_fee INTEGER NOT NULL DEFAULT 0 CHECK (late_fee_bps_of_visit_fee >= 0 AND late_fee_bps_of_visit_fee <= 10000),
    collection_mode VARCHAR(30) NOT NULL DEFAULT 'RECORDED_MANUAL'
        CHECK (collection_mode IN ('RECORDED_MANUAL')),
    tech_cancel_review_threshold INTEGER CHECK (tech_cancel_review_threshold IS NULL OR tech_cancel_review_threshold >= 1),
    tech_cancel_review_window_days INTEGER CHECK (tech_cancel_review_window_days IS NULL OR tech_cancel_review_window_days >= 1),
    notification_text TEXT NOT NULL,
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
    CONSTRAINT cancellation_effective_window_chk CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX cancellation_policies_lookup_idx
    ON cancellation_policies (actor_type, service_id, area_id, approval_status, effective_from DESC, version DESC);

-- -----------------------------------------------------------------------------
-- 6. Dispatch & Operating Hours Policy Configs (Append-Only, Versioned)
-- -----------------------------------------------------------------------------
CREATE TABLE dispatch_policy_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version INTEGER NOT NULL CHECK (version >= 1),
    waves_json JSONB NOT NULL,
    max_radius_km INTEGER NOT NULL CHECK (max_radius_km >= 1 AND max_radius_km <= 50),
    offer_window_seconds INTEGER NOT NULL CHECK (offer_window_seconds >= 5 AND offer_window_seconds <= 300),
    batch_size INTEGER NOT NULL CHECK (batch_size >= 1 AND batch_size <= 20),
    operating_start_local TIME NOT NULL,
    operating_end_local TIME NOT NULL,
    timezone VARCHAR(64) NOT NULL,
    no_tech_fallback VARCHAR(40) NOT NULL DEFAULT 'SCHEDULE_OR_WAITLIST',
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
    CONSTRAINT dispatch_effective_window_chk CHECK (effective_to IS NULL OR effective_to > effective_from),
    CONSTRAINT dispatch_operating_hours_chk CHECK (operating_end_local > operating_start_local)
);

CREATE INDEX dispatch_policy_configs_lookup_idx
    ON dispatch_policy_configs (approval_status, effective_from DESC, version DESC);

-- -----------------------------------------------------------------------------
-- 7. Warranty Policy Configs (Append-Only, Versioned)
-- -----------------------------------------------------------------------------
CREATE TABLE warranty_policy_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id UUID REFERENCES services(id),
    version INTEGER NOT NULL CHECK (version >= 1),
    duration_days INTEGER NOT NULL CHECK (duration_days >= 0 AND duration_days <= 365),
    claim_window_days INTEGER NOT NULL CHECK (claim_window_days >= 0 AND claim_window_days <= 365),
    covered_scope TEXT NOT NULL,
    exclusions TEXT NOT NULL,
    is_placeholder_text BOOLEAN NOT NULL DEFAULT TRUE,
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
    CONSTRAINT warranty_effective_window_chk CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX warranty_policy_configs_lookup_idx
    ON warranty_policy_configs (service_id, approval_status, effective_from DESC, version DESC);

-- -----------------------------------------------------------------------------
-- 8. Weekly Remittance Policy Configs (Append-Only, Versioned)
-- -----------------------------------------------------------------------------
CREATE TABLE weekly_remittance_policy_configs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version INTEGER NOT NULL CHECK (version >= 1),
    cutoff_day VARCHAR(16) NOT NULL
        CHECK (cutoff_day IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    statement_day VARCHAR(16) NOT NULL
        CHECK (statement_day IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    due_day VARCHAR(16) NOT NULL
        CHECK (due_day IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    grace_period_days INTEGER NOT NULL CHECK (grace_period_days >= 0 AND grace_period_days <= 30),
    require_admin_review_before_pause BOOLEAN NOT NULL DEFAULT TRUE,
    exclude_disputed_from_pause BOOLEAN NOT NULL DEFAULT TRUE,
    official_upi_id_placeholder VARCHAR(120) NOT NULL,
    official_bank_note TEXT NOT NULL,
    is_placeholder BOOLEAN NOT NULL DEFAULT TRUE,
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
    CONSTRAINT remittance_effective_window_chk CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX weekly_remittance_policy_lookup_idx
    ON weekly_remittance_policy_configs (approval_status, effective_from DESC, version DESC);
