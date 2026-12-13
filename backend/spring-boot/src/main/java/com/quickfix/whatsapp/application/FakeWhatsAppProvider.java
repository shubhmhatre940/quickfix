package com.quickfix.whatsapp.application;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local and test fake WhatsApp provider capturing all outbound messages in memory
 * and serving synthetic media bytes so the complete customer flow can be verified without Meta.
 */
@Component
@ConditionalOnProperty(prefix = "quickfix.whatsapp", name = "provider-mode", havingValue = "fake")
public class FakeWhatsAppProvider implements WhatsAppProvider {

    private static final byte[] SYNTHETIC_PNG =
            new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01, 0x02, 0x03};
    private static final byte[] SYNTHETIC_MP4 =
            new byte[] {0x00, 0x00, 0x00, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'};

    private final List<CapturedOutboundMessage> sentMessages = new CopyOnWriteArrayList<>();
    private final Map<String, DownloadedWhatsAppMedia> syntheticMedia = new ConcurrentHashMap<>();
    private final AtomicInteger failRemainingCount = new AtomicInteger(0);

    @Override
    public ProviderSendResult sendMessage(String recipientPhoneE164, OutboundWhatsAppPayload payload) {
        if (failRemainingCount.getAndUpdate(v -> Math.max(0, v - 1)) > 0) {
            throw new IllegalStateException("Simulated transient provider error");
        }
        String messageId = "wamid.fake." + UUID.randomUUID();
        sentMessages.add(new CapturedOutboundMessage(messageId, recipientPhoneE164, payload, Instant.now()));
        return new ProviderSendResult(messageId);
    }

    @Override
    public DownloadedWhatsAppMedia downloadMedia(String mediaId, String declaredContentType) {
        DownloadedWhatsAppMedia registered = syntheticMedia.get(mediaId);
        if (registered != null) {
            return registered;
        }
        if (declaredContentType != null && declaredContentType.toLowerCase().startsWith("video/")) {
            return new DownloadedWhatsAppMedia("video/mp4", SYNTHETIC_MP4);
        }
        return new DownloadedWhatsAppMedia("image/png", SYNTHETIC_PNG);
    }

    @Override
    public String adapterName() {
        return "FAKE";
    }

    public List<CapturedOutboundMessage> getSentMessages() {
        return List.copyOf(sentMessages);
    }

    public List<CapturedOutboundMessage> getSentMessagesFor(String phoneE164) {
        return sentMessages.stream()
                .filter(m -> m.recipientPhoneE164().equals(phoneE164))
                .toList();
    }

    public void registerSyntheticMedia(String mediaId, String contentType, byte[] bytes) {
        syntheticMedia.put(mediaId, new DownloadedWhatsAppMedia(contentType, bytes));
    }

    public void failNextAttempts(int count) {
        failRemainingCount.set(Math.max(0, count));
    }

    public void clear() {
        sentMessages.clear();
        syntheticMedia.clear();
        failRemainingCount.set(0);
    }

    public record CapturedOutboundMessage(
            String providerMessageId, String recipientPhoneE164, OutboundWhatsAppPayload payload, Instant sentAt) {}
}
