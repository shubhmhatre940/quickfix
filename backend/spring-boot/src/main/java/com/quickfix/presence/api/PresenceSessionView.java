package com.quickfix.presence.api;

import java.time.Instant;
import java.util.UUID;

public record PresenceSessionView(
        UUID technicianId,
        boolean online,
        PresenceStatus status,
        LocationState locationState,
        boolean locationSharingEnabled,
        LocationMode locationMode,
        UUID sessionId,
        Instant onlineSince,
        Instant onlineUntil,
        Instant lastSeenAt,
        Float latestAccuracyM,
        String latestLocationSource,
        Instant latestLocationAt,
        int waitingIntervalSeconds,
        int enRouteIntervalSeconds,
        int staleThresholdSeconds,
        int degradedAccuracyMeters,
        int onlineSessionDurationMinutes) {}
