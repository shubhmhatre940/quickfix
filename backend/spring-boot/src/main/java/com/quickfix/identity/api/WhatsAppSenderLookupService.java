package com.quickfix.identity.api;

import java.util.UUID;

/**
 * Resolves a WhatsApp sender's authoritative platform role strictly from registered
 * database phone records. Free-text role claims in chat messages are never trusted.
 */
public interface WhatsAppSenderLookupService {

    ResolvedWhatsAppSenderDto resolveOrRegisterSender(String phoneE164, String profileName);

    void updateCustomerPreferredLanguage(UUID customerId, String languageCode);
}
