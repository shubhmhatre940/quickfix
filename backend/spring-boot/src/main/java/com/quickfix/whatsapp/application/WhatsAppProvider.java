package com.quickfix.whatsapp.application;

/**
 * Abstraction over WhatsApp Cloud API delivery and media download.
 * Implemented by {@link MetaCloudWhatsAppProvider} for live Meta traffic and
 * {@link FakeWhatsAppProvider} for local development and automated testing.
 */
public interface WhatsAppProvider {

    ProviderSendResult sendMessage(String recipientPhoneE164, OutboundWhatsAppPayload payload);

    DownloadedWhatsAppMedia downloadMedia(String mediaId, String declaredContentType);

    String adapterName();

    record ProviderSendResult(String providerMessageId) {}

    record DownloadedWhatsAppMedia(String contentType, byte[] bytes) {}
}
