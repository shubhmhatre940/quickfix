-- =============================================================================
-- Flyway Migration V5: WhatsApp Outbox Atomic Claiming & Deduplication
-- Prevents concurrent outbox workers (webhook thread + scheduler) from sending
-- the same outbox row twice and enforces per-event reply deduplication.
-- =============================================================================

ALTER TABLE whatsapp_outbox_messages
    DROP CONSTRAINT IF EXISTS chk_outbox_status;

ALTER TABLE whatsapp_outbox_messages
    ADD CONSTRAINT chk_outbox_status CHECK (status IN (
        'PENDING', 'PROCESSING', 'SENT', 'DELIVERED', 'READ', 'FAILED', 'DEAD_LETTER'
    ));

ALTER TABLE whatsapp_outbox_messages
    ADD COLUMN IF NOT EXISTS claimed_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS source_event_id VARCHAR(160),
    ADD COLUMN IF NOT EXISTS reply_seq INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS uq_whatsapp_outbox_source_event_seq
    ON whatsapp_outbox_messages (source_event_id, reply_seq)
    WHERE source_event_id IS NOT NULL;
