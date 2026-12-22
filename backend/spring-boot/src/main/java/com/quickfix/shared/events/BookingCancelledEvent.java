package com.quickfix.shared.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published when a booking is cancelled so dispatch can close active offers,
 * presence can release any assigned technician, and tracking can revoke customer tokens.
 */
public record BookingCancelledEvent(
        UUID serviceRequestId,
        String bookingCode,
        UUID previouslyAssignedTechnicianId,
        String cancelledBy,
        String reason,
        Instant cancelledAt) {}
