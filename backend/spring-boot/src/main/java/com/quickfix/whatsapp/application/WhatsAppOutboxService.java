package com.quickfix.whatsapp.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.api.WhatsAppTemplateKey;
import com.quickfix.whatsapp.api.WhatsAppTemplateResolver;
import com.quickfix.whatsapp.domain.ConversationEntity;
import com.quickfix.whatsapp.domain.OutboxMessageKind;
import com.quickfix.whatsapp.domain.WhatsAppOutboxMessageEntity;
import com.quickfix.whatsapp.repository.ConversationRepository;
import com.quickfix.whatsapp.repository.WhatsAppOutboxRepository;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox for outbound WhatsApp messages with 24-hour customer-service window
 * enforcement, approved template resolution, atomic worker claiming (preventing concurrent
 * duplicate sends), per-event deduplication, safe retry/timeout handling, and delivery status updates.
 */
@Service
public class WhatsAppOutboxService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppOutboxService.class);

    private final WhatsAppOutboxRepository outboxRepository;
    private final WhatsAppOutboxClaimStore claimStore;
    private final ConversationRepository conversationRepository;
    private final WhatsAppProvider provider;
    private final WhatsAppTemplateResolver templateResolver;
    private final WhatsAppMenuLimitsProperties limits;
    private final WhatsAppMenuBuilder menuBuilder;
    private final ObjectMapper objectMapper;

    @SuppressWarnings("checkstyle:ParameterNumber")
    public WhatsAppOutboxService(
            WhatsAppOutboxRepository outboxRepository,
            WhatsAppOutboxClaimStore claimStore,
            ConversationRepository conversationRepository,
            WhatsAppProvider provider,
            WhatsAppTemplateResolver templateResolver,
            WhatsAppMenuLimitsProperties limits,
            WhatsAppMenuBuilder menuBuilder,
            ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.claimStore = claimStore;
        this.conversationRepository = conversationRepository;
        this.provider = provider;
        this.templateResolver = templateResolver;
        this.limits = limits;
        this.menuBuilder = menuBuilder;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public WhatsAppOutboxMessageEntity enqueueSessionMessage(
            UUID conversationId, String recipientPhoneE164, OutboundWhatsAppPayload payload) {
        return enqueueSessionMessage(conversationId, recipientPhoneE164, payload, null, 0);
    }

    @Transactional
    public WhatsAppOutboxMessageEntity enqueueSessionMessage(
            UUID conversationId,
            String recipientPhoneE164,
            OutboundWhatsAppPayload payload,
            String sourceEventId,
            int replySeq) {
        menuBuilder.validateMetaCompliance(payload);
        if (sourceEventId != null && !sourceEventId.isBlank()) {
            Optional<WhatsAppOutboxMessageEntity> existing =
                    outboxRepository.findBySourceEventIdAndReplySeq(sourceEventId, replySeq);
            if (existing.isPresent()) {
                LOGGER.info(
                        "Skipping duplicate WhatsApp outbox enqueue for event {} seq {} (existing outboxId={})",
                        sourceEventId,
                        replySeq,
                        existing.get().getId());
                return existing.get();
            }
        }
        Instant now = Instant.now();
        String json = serialize(payload);
        WhatsAppOutboxMessageEntity entity = new WhatsAppOutboxMessageEntity(
                UUID.randomUUID(),
                conversationId,
                recipientPhoneE164,
                payload.kind(),
                null,
                templateResolver.resolveLanguageCode(payload.languageCode()),
                json,
                true,
                limits.outboxMaxAttempts(),
                sourceEventId != null && !sourceEventId.isBlank() ? sourceEventId : null,
                replySeq,
                now);
        try {
            return outboxRepository.save(entity);
        } catch (DataIntegrityViolationException ex) {
            if (sourceEventId != null && !sourceEventId.isBlank()) {
                return outboxRepository
                        .findBySourceEventIdAndReplySeq(sourceEventId, replySeq)
                        .orElseThrow(() -> ex);
            }
            throw ex;
        }
    }

    @Transactional
    public WhatsAppOutboxMessageEntity enqueueTemplateMessage(
            UUID conversationId,
            String recipientPhoneE164,
            WhatsAppTemplateKey templateKey,
            String languageCode,
            List<String> bodyParams,
            String renderedFallbackText) {
        Instant now = Instant.now();
        String resolvedLang = templateResolver.resolveLanguageCode(languageCode);
        String templateName = templateResolver.resolveTemplateName(templateKey);
        OutboundWhatsAppPayload payload =
                OutboundWhatsAppPayload.template(templateName, resolvedLang, bodyParams, renderedFallbackText);
        WhatsAppOutboxMessageEntity entity = new WhatsAppOutboxMessageEntity(
                UUID.randomUUID(),
                conversationId,
                recipientPhoneE164,
                OutboxMessageKind.TEMPLATE,
                templateKey.name(),
                resolvedLang,
                serialize(payload),
                false,
                limits.outboxMaxAttempts(),
                now);
        return outboxRepository.save(entity);
    }

    /**
     * Atomically claims due {@code PENDING} rows ({@code FOR UPDATE SKIP LOCKED -> PROCESSING}) in a
     * short transaction, then sends each claimed message outside any row lock so concurrent callers
     * (webhook thread + scheduler) can never double-send the same outbox message.
     */
    public int dispatchDueMessages(Instant now) {
        Instant evalTime = now != null ? now : Instant.now();
        List<WhatsAppOutboxMessageEntity> claimed = claimStore.claimDueMessages(evalTime);
        int processed = 0;
        for (WhatsAppOutboxMessageEntity message : claimed) {
            dispatchClaimed(message, evalTime);
            processed++;
        }
        return processed;
    }

    @Transactional
    public void applyDeliveryStatus(String providerMessageId, String providerStatus, Instant timestamp) {
        if (providerMessageId == null || providerMessageId.isBlank()) {
            return;
        }
        outboxRepository.findByProviderMessageId(providerMessageId).ifPresent(entity -> {
            entity.applyDeliveryStatus(providerStatus, timestamp);
            outboxRepository.save(entity);
        });
    }

    private void dispatchClaimed(WhatsAppOutboxMessageEntity message, Instant now) {
        if (message.getProviderMessageId() != null
                && !message.getProviderMessageId().isBlank()) {
            LOGGER.warn("Skipping already-sent WhatsApp outbox message {}", message.getId());
            return;
        }
        if (message.getMessageKind() != OutboxMessageKind.TEMPLATE && message.isRequiresTemplateOutsideWindow()) {
            if (!isWithinCustomerServiceWindow(message, now)) {
                claimStore.markDeadLetter(message.getId(), "OUTSIDE_24H_WINDOW_TEMPLATE_REQUIRED", now);
                LOGGER.warn(
                        "Blocked non-template WhatsApp outbox message {} outside 24-hour customer service window",
                        message.getId());
                return;
            }
        }
        try {
            OutboundWhatsAppPayload payload = deserialize(message.getPayloadJson());
            menuBuilder.validateMetaCompliance(payload);
            WhatsAppProvider.ProviderSendResult result = provider.sendMessage(message.getRecipientPhoneE164(), payload);
            claimStore.markSent(message.getId(), result.providerMessageId(), now);
        } catch (RuntimeException ex) {
            if (isAmbiguousTimeout(ex)) {
                // Request may already have been delivered by Meta before read timeout; do NOT auto-retry
                claimStore.markAmbiguousTimeout(message.getId(), "AMBIGUOUS_TIMEOUT_NO_AUTO_RETRY", now);
                LOGGER.warn(
                        "WhatsApp outbox message {} hit an ambiguous transport timeout; marked FAILED without"
                                + " auto-retry to prevent duplicate delivery",
                        message.getId());
                return;
            }
            WhatsAppOutboxMessageEntity updated = claimStore.recordAttemptFailure(
                    message.getId(),
                    ex.getClass().getSimpleName() + ": delivery failed",
                    limits.outboxBaseBackoffSeconds(),
                    now);
            LOGGER.warn(
                    "WhatsApp outbox delivery attempt {}/{} failed for message {} (status={})",
                    updated != null ? updated.getAttemptCount() : message.getAttemptCount() + 1,
                    message.getMaxAttempts(),
                    message.getId(),
                    updated != null ? updated.getStatus() : "UNKNOWN");
        }
    }

    static boolean isAmbiguousTimeout(Throwable ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            if (cursor instanceof SocketTimeoutException || cursor instanceof HttpTimeoutException) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    private boolean isWithinCustomerServiceWindow(WhatsAppOutboxMessageEntity message, Instant now) {
        Optional<ConversationEntity> conv = message.getConversationId() != null
                ? conversationRepository.findById(message.getConversationId())
                : conversationRepository.findByPhoneE164(message.getRecipientPhoneE164());
        return conv.map(c -> c.isWithinCustomerServiceWindow(now, limits.customerServiceWindowHours()))
                .orElse(false);
    }

    private String serialize(OutboundWhatsAppPayload payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialise WhatsApp outbox payload", ex);
        }
    }

    private OutboundWhatsAppPayload deserialize(String json) {
        try {
            return objectMapper.readValue(json, OutboundWhatsAppPayload.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialise WhatsApp outbox payload", ex);
        }
    }
}
