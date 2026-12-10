package com.quickfix.tracking.api;

import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceStatus;
import java.time.Instant;

public record LocationIngestionResultDto(
        boolean accepted,
        boolean snapshotStored,
        boolean throttled,
        String throttleReason,
        LocationState locationState,
        PresenceStatus presenceStatus,
        Instant recordedAt,
        Instant serverReceivedAt,
        Float accuracyM) {}
