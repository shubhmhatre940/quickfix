package com.quickfix.booking.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateBookingRequestCommand(
        UUID customerId,
        UUID categoryId,
        UUID serviceId,
        UUID issueTypeId,
        String issueDescription,
        String preferredLanguage,
        BookingLocationSource locationSource,
        String addressLine,
        String landmark,
        String pincode,
        Double latitude,
        Double longitude,
        UUID serviceAreaId,
        Instant scheduledFor,
        boolean outsideOperatingHours,
        List<BookingMediaDraftDto> media) {}
