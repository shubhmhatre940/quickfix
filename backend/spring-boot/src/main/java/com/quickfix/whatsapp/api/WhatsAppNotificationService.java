package com.quickfix.whatsapp.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Outbound WhatsApp notification port for dispatch offers and live tracking updates.
 * Always routes through the existing transactional outbox and WhatsAppProvider interface,
 * respecting the 24-hour customer service window and approved templates.
 */
public interface WhatsAppNotificationService {

    void sendTechnicianOfferAlert(TechnicianOfferAlertCommand command);

    void sendCustomerDispatchSearching(CustomerDispatchSearchingCommand command);

    void sendCustomerTechnicianAssigned(CustomerTechnicianAssignedCommand command);

    void sendCustomerNoTechnician(CustomerNoTechnicianCommand command);

    void sendCustomerStatusUpdate(CustomerStatusUpdateCommand command);

    record TechnicianOfferAlertCommand(
            UUID offerId,
            UUID serviceRequestId,
            String bookingCode,
            String technicianPhoneE164,
            String languageCode,
            String serviceName,
            String issueSummary,
            String localitySummary,
            long visitFeePaise,
            boolean visitFeeIsPlaceholder,
            int offerWindowSeconds,
            Instant expiresAt) {}

    record CustomerDispatchSearchingCommand(
            UUID serviceRequestId, String bookingCode, String customerPhoneE164, String languageCode) {}

    record CustomerTechnicianAssignedCommand(
            UUID serviceRequestId,
            String bookingCode,
            String customerPhoneE164,
            String languageCode,
            String technicianFirstName,
            String serviceName,
            String trackingUrl) {}

    record CustomerNoTechnicianCommand(
            UUID serviceRequestId, String bookingCode, String customerPhoneE164, String languageCode) {}

    record CustomerStatusUpdateCommand(
            UUID serviceRequestId,
            String bookingCode,
            String customerPhoneE164,
            String languageCode,
            String status,
            String technicianFirstName,
            String trackingUrl) {}
}
