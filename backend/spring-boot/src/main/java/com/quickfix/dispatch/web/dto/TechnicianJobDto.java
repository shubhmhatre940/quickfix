package com.quickfix.dispatch.web.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Post-acceptance job detail revealed exclusively to the assigned technician.
 */
public record TechnicianJobDto(
        UUID requestId,
        String bookingCode,
        String status,
        String serviceName,
        String issueDescription,
        String localitySummary,
        String fullAddressLine,
        String landmark,
        String pincode,
        Double destinationLatitude,
        Double destinationLongitude,
        String googleMapsNavigationUrl,
        String customerDisplayName,
        String customerPhoneE164,
        long visitFeePaise,
        boolean visitFeeIsPlaceholder,
        Instant assignedAt,
        Instant enRouteAt,
        Instant arrivedAt,
        Instant createdAt) {}
