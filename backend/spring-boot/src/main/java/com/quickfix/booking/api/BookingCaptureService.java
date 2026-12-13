package com.quickfix.booking.api;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Public booking capture contract called by WhatsApp and later operational channels.
 * All commercial policy resolution (visiting fee, commission snapshot, cancellation summary)
 * and operating-hours evaluation stay encapsulated inside the booking/pricing/configpolicy layers.
 */
public interface BookingCaptureService {

    BookingPreviewDto previewBooking(UUID serviceId, UUID serviceAreaId, Instant atTime);

    BookingRequestDto createServiceRequest(CreateBookingRequestCommand command);

    BookingRequestDto cancelBeforeAssignment(UUID requestId, UUID customerId, String reason);

    Optional<BookingRequestDto> findLatestCancellableRequestForCustomer(UUID customerId);

    BookingMediaDraftDto storeCustomerMedia(
            String mediaType, String providerMediaId, String contentType, byte[] content);

    Optional<UUID> resolveMatchingServiceArea(Double latitude, Double longitude, String addressText);
}
