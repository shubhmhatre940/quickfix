-- =============================================================================
-- Flyway Migration V4: WhatsApp Customer Journey & Booking Capture
-- Plan V2.0 Sections 3.1, 5.3, 7, 11, 12.4, 13
-- All monetary amounts are stored as integer paise (BIGINT).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Customers (owned by identity module)
-- -----------------------------------------------------------------------------
CREATE TABLE customers (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone_e164         VARCHAR(20)  NOT NULL UNIQUE,
    display_name       VARCHAR(150),
    preferred_language VARCHAR(10)  NOT NULL DEFAULT 'en',
    opted_in           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_customers_phone ON customers (phone_e164);

-- -----------------------------------------------------------------------------
-- 2. Customer Addresses (owned by booking module)
-- -----------------------------------------------------------------------------
CREATE TABLE customer_addresses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id     UUID        NOT NULL REFERENCES customers (id),
    service_area_id UUID        REFERENCES service_areas (id),
    label           VARCHAR(60),
    address_line    TEXT        NOT NULL,
    landmark        VARCHAR(255),
    pincode         VARCHAR(12),
    location        GEOGRAPHY(POINT, 4326),
    location_source VARCHAR(30) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_customer_address_source CHECK (location_source IN ('WHATSAPP_PIN', 'MANUAL_ADDRESS'))
);

CREATE INDEX idx_customer_addresses_customer ON customer_addresses (customer_id, created_at DESC);
CREATE INDEX idx_customer_addresses_location_gix ON customer_addresses USING GIST (location);

-- -----------------------------------------------------------------------------
-- 3. Service Requests (owned by booking module)
-- -----------------------------------------------------------------------------
CREATE TABLE service_requests (
    id                                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_code                         VARCHAR(32) NOT NULL UNIQUE,
    customer_id                          UUID        NOT NULL REFERENCES customers (id),
    address_id                           UUID        NOT NULL REFERENCES customer_addresses (id),
    service_area_id                      UUID        REFERENCES service_areas (id),
    category_id                          UUID        NOT NULL REFERENCES service_categories (id),
    service_id                           UUID        NOT NULL REFERENCES services (id),
    issue_type_id                        UUID        REFERENCES service_issue_types (id),
    issue_description                    TEXT        NOT NULL,
    status                               VARCHAR(30) NOT NULL DEFAULT 'CREATED',
    preferred_language                   VARCHAR(10) NOT NULL DEFAULT 'en',
    scheduled_for                        TIMESTAMPTZ,
    outside_operating_hours              BOOLEAN     NOT NULL DEFAULT FALSE,
    customer_consent_at                  TIMESTAMPTZ NOT NULL,
    visit_fee_paise                      BIGINT      NOT NULL DEFAULT 0,
    visit_fee_config_id                  UUID,
    visit_fee_config_version             INTEGER,
    visit_fee_adjustable_in_quote        BOOLEAN     NOT NULL DEFAULT TRUE,
    visit_fee_commissionable             BOOLEAN     NOT NULL DEFAULT FALSE,
    visit_fee_is_placeholder             BOOLEAN     NOT NULL DEFAULT TRUE,
    commission_rule_id                   UUID,
    commission_rule_version              INTEGER,
    commission_rate_bps                  INTEGER     NOT NULL DEFAULT 1200,
    customer_cancellation_policy_id      UUID,
    customer_cancellation_policy_version INTEGER,
    cancellation_fee_enabled             BOOLEAN     NOT NULL DEFAULT FALSE,
    cancellation_fee_summary             TEXT,
    cancelled_at                         TIMESTAMPTZ,
    cancelled_by                         VARCHAR(30),
    cancellation_reason                  TEXT,
    assessed_cancellation_fee_paise      BIGINT      NOT NULL DEFAULT 0,
    cancellation_fee_collection_status   VARCHAR(30),
    created_at                           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_service_requests_status CHECK (status IN (
        'CREATED', 'SEARCHING', 'OFFERED', 'ASSIGNED', 'EN_ROUTE', 'ARRIVED',
        'QUOTE_PENDING', 'QUOTE_APPROVED', 'IN_PROGRESS', 'COMPLETION_PENDING',
        'COMPLETED', 'DISPUTED', 'CANCELLED', 'NO_TECHNICIAN'
    )),
    CONSTRAINT chk_service_requests_visit_fee_nonneg CHECK (visit_fee_paise >= 0),
    CONSTRAINT chk_service_requests_cancel_fee_nonneg CHECK (assessed_cancellation_fee_paise >= 0)
);

CREATE INDEX idx_service_requests_customer_status ON service_requests (customer_id, status, created_at DESC);
CREATE INDEX idx_service_requests_status_created ON service_requests (status, created_at DESC);
CREATE INDEX idx_service_requests_service_id ON service_requests (service_id);

-- -----------------------------------------------------------------------------
-- 4. Service Request Private Media References (owned by booking module)
-- -----------------------------------------------------------------------------
CREATE TABLE service_request_media (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_request_id UUID         NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    media_type         VARCHAR(20)  NOT NULL,
    provider_media_id  VARCHAR(150),
    storage_key        VARCHAR(255) NOT NULL,
    content_type       VARCHAR(80)  NOT NULL,
    size_bytes         BIGINT       NOT NULL,
    sha256_checksum    VARCHAR(64)  NOT NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_service_request_media_type CHECK (media_type IN ('IMAGE', 'VIDEO')),
    CONSTRAINT chk_service_request_media_size CHECK (size_bytes > 0)
);

CREATE INDEX idx_service_request_media_request ON service_request_media (service_request_id, created_at ASC);

-- -----------------------------------------------------------------------------
-- 5. WhatsApp Inbound Webhook Events (persisted BEFORE processing — idempotent)
-- -----------------------------------------------------------------------------
CREATE TABLE webhook_events (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_event_id VARCHAR(160) NOT NULL UNIQUE,
    event_type        VARCHAR(40)  NOT NULL,
    sender_phone_hash VARCHAR(64),
    event_timestamp   TIMESTAMPTZ,
    processing_status VARCHAR(30)  NOT NULL DEFAULT 'RECEIVED',
    payload_summary   JSONB        NOT NULL DEFAULT '{}'::jsonb,
    error_code        VARCHAR(80),
    received_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    processed_at      TIMESTAMPTZ,
    CONSTRAINT chk_webhook_event_type CHECK (event_type IN ('MESSAGE', 'STATUS', 'UNKNOWN')),
    CONSTRAINT chk_webhook_processing_status CHECK (processing_status IN (
        'RECEIVED', 'PROCESSING', 'PROCESSED', 'IGNORED_DUPLICATE', 'IGNORED_OUT_OF_ORDER', 'FAILED'
    ))
);

CREATE INDEX idx_webhook_events_status_received ON webhook_events (processing_status, received_at DESC);

-- -----------------------------------------------------------------------------
-- 6. WhatsApp Conversations (explicit state machine, timeout & 24h window)
-- -----------------------------------------------------------------------------
CREATE TABLE conversations (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone_e164            VARCHAR(20) NOT NULL UNIQUE,
    sender_role           VARCHAR(30) NOT NULL,
    customer_id           UUID        REFERENCES customers (id),
    state                 VARCHAR(50) NOT NULL,
    language              VARCHAR(10) NOT NULL DEFAULT 'en',
    context_json          JSONB       NOT NULL DEFAULT '{}'::jsonb,
    last_inbound_at       TIMESTAMPTZ,
    last_inbound_event_ts TIMESTAMPTZ,
    expires_at            TIMESTAMPTZ,
    version               BIGINT      NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_conversations_sender_role CHECK (sender_role IN ('CUSTOMER', 'TECHNICIAN', 'ADMIN', 'UNKNOWN'))
);

CREATE INDEX idx_conversations_state_expires ON conversations (state, expires_at);

-- -----------------------------------------------------------------------------
-- 7. WhatsApp Transactional Outbox (retries, backoff & delivery status)
-- -----------------------------------------------------------------------------
CREATE TABLE whatsapp_outbox_messages (
    id                               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id                  UUID         REFERENCES conversations (id),
    recipient_phone_e164             VARCHAR(20)  NOT NULL,
    message_kind                     VARCHAR(30)  NOT NULL,
    template_key                     VARCHAR(60),
    language_code                    VARCHAR(10)  NOT NULL DEFAULT 'en',
    payload_json                     JSONB        NOT NULL,
    requires_template_outside_window BOOLEAN      NOT NULL DEFAULT FALSE,
    status                           VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    provider_message_id              VARCHAR(160),
    attempt_count                    INTEGER      NOT NULL DEFAULT 0,
    max_attempts                     INTEGER      NOT NULL DEFAULT 5,
    next_retry_at                    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_error                       VARCHAR(255),
    created_at                       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    sent_at                          TIMESTAMPTZ,
    delivered_at                     TIMESTAMPTZ,
    read_at                          TIMESTAMPTZ,
    updated_at                       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_outbox_message_kind CHECK (message_kind IN ('TEXT', 'REPLY_BUTTONS', 'LIST', 'TEMPLATE')),
    CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'SENT', 'DELIVERED', 'READ', 'FAILED', 'DEAD_LETTER'))
);

CREATE INDEX idx_whatsapp_outbox_dispatch ON whatsapp_outbox_messages (status, next_retry_at ASC);
CREATE INDEX idx_whatsapp_outbox_provider_msg ON whatsapp_outbox_messages (provider_message_id);
