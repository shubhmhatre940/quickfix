package com.quickfix.presence.api;

import java.time.Instant;
import java.util.UUID;

public record OnlineTechnicianPresenceDto(
        UUID technicianId,
        boolean online,
        PresenceStatus status,
        LocationState locationState,
        LocationMode locationMode,
        Instant onlineUntil,
        Double latitude,
        Double longitude,
        Float accuracyM,
        Instant locationAt,
        Instant lastSeenAt,
        boolean stale) {}
