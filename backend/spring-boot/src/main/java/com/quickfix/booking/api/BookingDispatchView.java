package com.quickfix.booking.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Cross-module read view of a booking request for dispatch, live tracking, and admin operations.
 * Full customer address and phone are only released to the assigned technician or authorised admins.
 */
public record BookingDispatchView(
        UUID id,
        String bookingCode,
        UUID customerId,
        String customerDisplayName,
        String customerPhoneE164,
        String preferredLanguage,
        UUID categoryId,
        UUID serviceId,
        String serviceName,
        UUID issueTypeId,
        String issueDescription,
        UUID serviceAreaId,
        String areaName,
        String localitySummary,
        String fullAddressLine,
        String landmark,
        String pincode,
        Double latitude,
        Double longitude,
        BookingStatus status,
        long visitFeePaise,
        boolean visitFeeIsPlaceholder,
        Instant scheduledFor,
        boolean outsideOperatingHours,
        UUID assignedTechnicianId,
        Instant assignedAt,
        Instant enRouteAt,
        Instant arrivedAt,
        Instant dispatchStartedAt,
        int currentWave,
        int reassignmentCount,
        Instant noTechnicianAt,
        Instant createdAt) {}
