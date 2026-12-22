package com.quickfix.shared.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published when a customer confirms a new booking request (status CREATED).
 */
public record BookingCreatedEvent(
        UUID serviceRequestId, String bookingCode, Instant scheduledFor, boolean outsideOperatingHours) {}
