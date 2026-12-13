package com.quickfix.whatsapp.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.api.WhatsAppTemplateKey;
import com.quickfix.whatsapp.api.WhatsAppTemplateResolver;
import com.quickfix.whatsapp.domain.ConversationEntity;
import com.quickfix.whatsapp.domain.OutboxMessageKind;
import com.quickfix.whatsapp.domain.OutboxStatus;
import com.quickfix.whatsapp.domain.WhatsAppOutboxMessageEntity;
import com.quickfix.whatsapp.repository.ConversationRepository;
import com.quickfix.whatsapp.repository.WhatsAppOutboxRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox for outbound WhatsApp messages with 24-hour customer-service window
 * enforcement, approved template resolution, exponential backoff retries, and delivery status updates.
 */
@Service
public class WhatsAppOutboxService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppOutboxService.class);

    private final WhatsAppOutboxRepository outboxRepository;
    private final ConversationRepository conversationRepository;
    private final WhatsAppProvider provider;
    private final WhatsAppTemplateResolver templateResolver;
    private final WhatsAppMenuLimitsProperties limits;
    private final ObjectMapper objectMapper;

    public WhatsAppOutboxService(
            WhatsAppOutboxRepository outboxRepository,
            ConversationRepository conversationRepository,
            WhatsAppProvider provider,
            WhatsAppTemplateResolver templateResolver,
            WhatsAppMenuLimitsProperties limits,
            ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.conversationRepository = conversationRepository;
        this.provider = provider;
        this.templateResolver = templateResolver;
        this.limits = limits;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public WhatsAppOutboxMessageEntity enqueueSessionMessage(
            UUID conversationId, String recipientPhoneE164, OutboundWhatsAppPayload payload) {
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
                now);
        return outboxRepository.save(entity);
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

    @Transactional
    public int dispatchDueMessages(Instant now) {
        Instant evalTime = now != null ? now : Instant.now();
        List<WhatsAppOutboxMessageEntity> due =
                outboxRepository.findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(
                        OutboxStatus.PENDING, evalTime);
        int processed = 0;
        for (WhatsAppOutboxMessageEntity message : due) {
            dispatchSingle(message, evalTime);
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

    private void dispatchSingle(WhatsAppOutboxMessageEntity message, Instant now) {
        if (message.getMessageKind() != OutboxMessageKind.TEMPLATE && message.isRequiresTemplateOutsideWindow()) {
            if (!isWithinCustomerServiceWindow(message, now)) {
                message.markDeadLetter("OUTSIDE_24H_WINDOW_TEMPLATE_REQUIRED", now);
                outboxRepository.save(message);
                LOGGER.warn(
                        "Blocked non-template WhatsApp outbox message {} outside 24-hour customer service window",
                        message.getId());
                return;
            }
        }
        try {
            OutboundWhatsAppPayload payload = deserialize(message.getPayloadJson());
            WhatsAppProvider.ProviderSendResult result = provider.sendMessage(message.getRecipientPhoneE164(), payload);
            message.markSent(result.providerMessageId(), now);
            outboxRepository.save(message);
        } catch (RuntimeException ex) {
            message.recordAttemptFailure(
                    ex.getClass().getSimpleName() + ": delivery failed", limits.outboxBaseBackoffSeconds(), now);
            outboxRepository.save(message);
            LOGGER.warn(
                    "WhatsApp outbox delivery attempt {}/{} failed for message {} (status={})",
                    message.getAttemptCount(),
                    message.getMaxAttempts(),
                    message.getId(),
                    message.getStatus());
        }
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
