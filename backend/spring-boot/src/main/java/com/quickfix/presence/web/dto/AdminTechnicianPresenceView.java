package com.quickfix.presence.web.dto;

import com.quickfix.presence.api.LocationMode;
import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceStatus;
import java.time.Instant;
import java.util.UUID;

public record AdminTechnicianPresenceView(
        UUID technicianId,
        boolean online,
        PresenceStatus status,
        LocationState locationState,
        boolean locationSharingEnabled,
        LocationMode locationMode,
        Instant onlineSince,
        Instant onlineUntil,
        Instant lastSeenAt,
        Float latestAccuracyM,
        Instant latestLocationAt,
        boolean stale) {}
