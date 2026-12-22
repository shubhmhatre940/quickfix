package com.quickfix.shared.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published whenever a technician's live presence/location changes (fresh fix,
 * degraded fix, marked STALE, or went OFFLINE) so real-time WebSocket subscribers receive
 * immediate, honest state updates without ever presenting stale coordinates as LIVE.
 */
public record TechnicianLocationUpdatedEvent(
        UUID technicianId,
        boolean online,
        String presenceStatus,
        String locationState,
        String locationMode,
        Double latitude,
        Double longitude,
        Float accuracyM,
        Instant recordedAt,
        Instant occurredAt) {}
