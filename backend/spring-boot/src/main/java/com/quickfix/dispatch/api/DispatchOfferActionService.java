package com.quickfix.dispatch.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Public dispatch action port invoked by WhatsApp handlers so accept/decline from WhatsApp
 * and Technician Portal operate on the exact same offer record, and customer "retry" restarts
 * NO_TECHNICIAN bookings.
 */
public interface DispatchOfferActionService {

    OfferActionOutcomeDto acceptOfferFromWhatsApp(UUID offerId, UUID technicianId);

    OfferActionOutcomeDto declineOfferFromWhatsApp(UUID offerId, UUID technicianId, String reason);

    Optional<UUID> findLatestPendingOfferIdForTechnician(UUID technicianId);

    Optional<String> retryCustomerNoTechnicianBooking(UUID customerId);

    record OfferActionOutcomeDto(boolean succeeded, String bookingCode, String messageCode) {}
}
