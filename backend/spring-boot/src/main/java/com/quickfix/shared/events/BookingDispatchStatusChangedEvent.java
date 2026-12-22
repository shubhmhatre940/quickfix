package com.quickfix.shared.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event broadcast whenever a booking changes dispatch/assignment/travel status
 * so live operations maps and booking-scoped tracking channels stay synchronized.
 */
public record BookingDispatchStatusChangedEvent(
        UUID serviceRequestId,
        String bookingCode,
        String status,
        UUID assignedTechnicianId,
        int currentWave,
        Instant occurredAt) {}
