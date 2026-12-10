package com.quickfix.presence.api;

import java.time.Instant;
import java.util.UUID;

public record ActiveLocationSessionDto(
        UUID technicianId,
        UUID sessionId,
        PresenceStatus status,
        LocationMode locationMode,
        boolean locationSharingEnabled,
        Instant onlineUntil,
        Double latestLatitude,
        Double latestLongitude,
        Instant latestLocationAt,
        Instant lastSeenAt) {}
