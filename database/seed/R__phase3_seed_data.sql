-- =============================================================================
-- QuickFix Phase 3 Binding Seed Data (LOCAL AND TEST PROFILES ONLY)
-- Source of truth: docs/decision-register.md (FD-05, FD-06, FD-15), Plan §4 & §14
-- =============================================================================

INSERT INTO tracking_presence_policy_configs (
    id,
    version,
    tracking_model,
    waiting_interval_seconds,
    en_route_interval_seconds,
    stale_threshold_seconds,
    degraded_accuracy_meters,
    max_acceptable_accuracy_meters,
    max_timestamp_age_seconds,
    max_future_skew_seconds,
    min_update_interval_seconds,
    min_movement_meters,
    online_session_duration_minutes,
    raw_location_retention_days,
    current_agreement_version,
    agreement_is_placeholder,
    effective_from,
    approval_status,
    change_reason
) VALUES (
    'b0000000-0000-4000-8000-000000000001',
    1,
    'PORTAL_ONLY',
    30,
    10,
    45,
    100,
    500,
    120,
    15,
    4,
    10,
    120,
    30,
    'v1.0-PLACEHOLDER-TEST-MODE',
    TRUE,
    '2026-01-01T00:00:00Z',
    'APPROVED',
    'Phase 3 binding defaults from FD-05/FD-06 (30s wait, 10s en route, 45s stale, 2h session, 30d retention, placeholder terms)'
) ON CONFLICT (id) DO NOTHING;
