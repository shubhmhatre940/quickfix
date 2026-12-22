package com.quickfix.whatsapp.application;

import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.WebhookRateLimiter;
import com.quickfix.whatsapp.domain.MetaSignatureVerifier;
import com.quickfix.whatsapp.domain.WebhookEventType;
import com.quickfix.whatsapp.domain.WhatsAppLogMasker;
import com.quickfix.whatsapp.web.dto.SimulatorInboundRequest;
import com.quickfix.whatsapp.web.dto.WebhookAckResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Handles Meta WhatsApp webhook subscription verification, HMAC-SHA256 signature verification,
 * rate limiting, persist-before-process idempotency, and rapid async dispatch.
 */
@Service
public class WhatsAppWebhookService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppWebhookService.class);

    private final WhatsAppConfigProperties config;
    private final WebhookRateLimiter webhookRateLimiter;
    private final MetaWebhookParser parser;
    private final WhatsAppWebhookEventRecorder eventRecorder;
    private final WhatsAppConversationEngine conversationEngine;
    private final WhatsAppOutboxService outboxService;
    private final Executor webhookExecutor;

    public WhatsAppWebhookService(
            WhatsAppConfigProperties config,
            WebhookRateLimiter webhookRateLimiter,
            MetaWebhookParser parser,
            WhatsAppWebhookEventRecorder eventRecorder,
            WhatsAppConversationEngine conversationEngine,
            WhatsAppOutboxService outboxService,
            @Qualifier("whatsappWebhookExecutor") Executor webhookExecutor) {
        this.config = config;
        this.webhookRateLimiter = webhookRateLimiter;
        this.parser = parser;
        this.eventRecorder = eventRecorder;
        this.conversationEngine = conversationEngine;
        this.outboxService = outboxService;
        this.webhookExecutor = webhookExecutor;
    }

    public String verifySubscription(String mode, String verifyToken, String challenge, String sourceIp) {
        enforceRateLimit("ip:" + sourceIp);
        if (mode == null && verifyToken == null) {
            LOGGER.warn("Rejected WhatsApp webhook GET request missing hub.mode and hub.verify_token query parameters");
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "INVALID_WEBHOOK_VERIFY_TOKEN",
                    "Missing hub.mode and hub.verify_token query parameters; this endpoint is called by Meta during"
                            + " webhook verification");
        }
        if (config.webhookVerifyToken() == null || config.webhookVerifyToken().isBlank()) {
            LOGGER.warn("Rejected WhatsApp webhook GET verification because WHATSAPP_WEBHOOK_VERIFY_TOKEN is not"
                    + " configured");
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "INVALID_WEBHOOK_VERIFY_TOKEN",
                    "Webhook verify token is not configured in the running backend environment");
        }
        if (!"subscribe".equals(mode)
                || !MetaSignatureVerifier.constantTimeEquals(config.webhookVerifyToken(), verifyToken)) {
            LOGGER.warn("Rejected WhatsApp webhook GET verification challenge");
            throw new ApiException(HttpStatus.FORBIDDEN, "INVALID_WEBHOOK_VERIFY_TOKEN", "Webhook verification failed");
        }
        return challenge != null ? challenge : "";
    }

    public WebhookAckResponse ingestWebhook(byte[] rawPayload, String signatureHeader, String sourceIp) {
        enforceRateLimit("ip:" + sourceIp);
        if (!MetaSignatureVerifier.verifySignature(rawPayload, signatureHeader, config.appSecret())) {
            LOGGER.warn("Rejected WhatsApp webhook POST with missing or invalid X-Hub-Signature-256");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_SIGNATURE", "Invalid webhook signature");
        }

        List<MetaWebhookParser.ParsedWebhookEvent> parsedEvents;
        try {
            parsedEvents = parser.parse(rawPayload);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_WEBHOOK_PAYLOAD", "Malformed webhook JSON");
        }

        List<RecordedWorkItem> workItems = new ArrayList<>();
        int duplicates = 0;
        for (MetaWebhookParser.ParsedWebhookEvent event : parsedEvents) {
            Optional<UUID> recordedId = eventRecorder.recordIfNew(event);
            if (recordedId.isPresent()) {
                workItems.add(new RecordedWorkItem(recordedId.get(), event));
            } else {
                duplicates++;
                if (event.eventType() == WebhookEventType.MESSAGE) {
                    LOGGER.warn(
                            "WhatsApp inbound message produced no reply: eventId={}, sender={},"
                                    + " reason=DUPLICATE_PROVIDER_EVENT",
                            event.providerEventId(),
                            WhatsAppLogMasker.maskPhone(event.senderPhoneE164()));
                }
            }
        }

        if (parsedEvents.isEmpty()) {
            LOGGER.warn("WhatsApp inbound produced no reply: reason=NO_ACTIONABLE_EVENTS_IN_PAYLOAD"
                    + " (verify Meta webhook 'messages' field subscription)");
        } else {
            LOGGER.info(
                    "WhatsApp inbound received: parsedEvents={}, acceptedEvents={}, duplicateEvents={}",
                    parsedEvents.size(),
                    workItems.size(),
                    duplicates);
        }

        if (!workItems.isEmpty()) {
            Runnable processor = () -> processRecordedBatch(workItems);
            if (config.asyncProcessing()) {
                CompletableFuture.runAsync(processor, webhookExecutor);
            } else {
                processor.run();
            }
        }

        return new WebhookAckResponse("ACCEPTED", workItems.size(), duplicates);
    }

    public WebhookAckResponse simulateLocalInbound(SimulatorInboundRequest request) {
        String eventId = request.eventId() != null && !request.eventId().isBlank()
                ? request.eventId().trim()
                : "sim-" + UUID.randomUUID();
        String kind = request.kind() != null && !request.kind().isBlank()
                ? request.kind().trim().toUpperCase()
                : "TEXT";
        MetaWebhookParser.InboundMessagePayload payload = new MetaWebhookParser.InboundMessagePayload(
                kind,
                request.text(),
                request.interactiveId(),
                request.mediaId(),
                request.mediaMimeType(),
                request.latitude(),
                request.longitude(),
                request.locationName(),
                request.locationAddress());
        MetaWebhookParser.ParsedWebhookEvent event = new MetaWebhookParser.ParsedWebhookEvent(
                eventId,
                WebhookEventType.MESSAGE,
                request.senderPhoneE164(),
                request.profileName(),
                Instant.now(),
                payload,
                null);

        Optional<UUID> recordedId = eventRecorder.recordIfNew(event);
        if (recordedId.isEmpty()) {
            return new WebhookAckResponse("DUPLICATE", 0, 1);
        }
        processRecordedBatch(List.of(new RecordedWorkItem(recordedId.get(), event)));
        return new WebhookAckResponse("PROCESSED", 1, 0);
    }

    private void processRecordedBatch(List<RecordedWorkItem> items) {
        for (RecordedWorkItem item : items) {
            try {
                MetaWebhookParser.ParsedWebhookEvent event = item.event();
                String maskedSender = WhatsAppLogMasker.maskPhone(event.senderPhoneE164());
                if (event.eventType() == WebhookEventType.STATUS && event.deliveryStatus() != null) {
                    LOGGER.info(
                            "WhatsApp inbound received: eventId={}, type=STATUS, deliveryStatus={}, sender={}",
                            event.providerEventId(),
                            event.deliveryStatus().status(),
                            maskedSender);
                    outboxService.applyDeliveryStatus(
                            event.deliveryStatus().providerMessageId(),
                            event.deliveryStatus().status(),
                            event.deliveryStatus().timestamp());
                    eventRecorder.markProcessed(item.recordId());
                } else if (event.eventType() == WebhookEventType.MESSAGE && event.message() != null) {
                    LOGGER.info(
                            "WhatsApp inbound received: eventId={}, type=MESSAGE, messageKind={}, sender={}",
                            event.providerEventId(),
                            event.message().kind(),
                            maskedSender);
                    WhatsAppConversationEngine.HandlingOutcome outcome = conversationEngine.handleInboundMessage(event);
                    if (outcome == WhatsAppConversationEngine.HandlingOutcome.IGNORED_OUT_OF_ORDER) {
                        eventRecorder.markIgnoredOutOfOrder(item.recordId());
                        LOGGER.warn(
                                "WhatsApp inbound message produced no reply: eventId={}, sender={},"
                                        + " reason=IGNORED_OUT_OF_ORDER",
                                event.providerEventId(),
                                maskedSender);
                    } else {
                        eventRecorder.markProcessed(item.recordId());
                    }
                    outboxService.dispatchDueMessages(Instant.now());
                } else {
                    LOGGER.warn(
                            "WhatsApp inbound event produced no reply: eventId={}, sender={},"
                                    + " reason=UNHANDLED_EVENT_TYPE (eventType={})",
                            event.providerEventId(),
                            maskedSender,
                            event.eventType());
                    eventRecorder.markProcessed(item.recordId());
                }
            } catch (RuntimeException ex) {
                eventRecorder.markFailed(item.recordId(), ex.getClass().getSimpleName());
                LOGGER.warn(
                        "WhatsApp inbound message produced no reply: eventId={}, sender={},"
                                + " reason=PROCESSING_EXCEPTION ({})",
                        item.event().providerEventId(),
                        WhatsAppLogMasker.maskPhone(item.event().senderPhoneE164()),
                        ex.getClass().getSimpleName());
                LOGGER.error(
                        "Failed processing WhatsApp webhook event {}",
                        item.event().providerEventId(),
                        ex);
            }
        }
    }

    private void enforceRateLimit(String key) {
        if (!webhookRateLimiter.tryConsume(key)) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "WEBHOOK_RATE_LIMITED",
                    "Too many webhook requests; retry later",
                    (long) webhookRateLimiter.retryAfterSeconds());
        }
    }

    private record RecordedWorkItem(UUID recordId, MetaWebhookParser.ParsedWebhookEvent event) {}
}
