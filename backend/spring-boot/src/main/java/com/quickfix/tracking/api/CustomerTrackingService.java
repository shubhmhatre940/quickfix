package com.quickfix.tracking.api;

import java.time.Instant;
import java.util.UUID;

public interface CustomerTrackingService {

    IssuedTrackingTokenDto issueTokenForBooking(UUID serviceRequestId, Instant now);

    void revokeTokensForBooking(UUID serviceRequestId, String reason, Instant now);

    VerifiedTrackingTokenDto verifyToken(String rawToken);

    VerifiedTrackingTokenDto verifyTokenForBooking(String rawToken, UUID expectedBookingId);

    CustomerTrackingViewDto getCustomerTrackingView(String rawToken, String preferredLang);
}
