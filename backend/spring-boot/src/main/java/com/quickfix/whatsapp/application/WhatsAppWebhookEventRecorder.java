package com.quickfix.whatsapp.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.domain.MetaSignatureVerifier;
import com.quickfix.whatsapp.domain.WebhookEventEntity;
import com.quickfix.whatsapp.repository.WebhookEventRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists every provider event ID in {@code webhook_events} BEFORE processing in an independent
 * transaction so concurrent or repeated deliveries are guaranteed idempotent.
 */
@Service
public class WhatsAppWebhookEventRecorder {

    private final WebhookEventRepository webhookEventRepository;
    private final ObjectMapper objectMapper;

    public WhatsAppWebhookEventRecorder(WebhookEventRepository webhookEventRepository, ObjectMapper objectMapper) {
        this.webhookEventRepository = webhookEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<UUID> recordIfNew(MetaWebhookParser.ParsedWebhookEvent event) {
        if (webhookEventRepository.existsByProviderEventId(event.providerEventId())) {
            return Optional.empty();
        }
        String senderHash =
                event.senderPhoneE164() != null ? MetaSignatureVerifier.sha256Hex(event.senderPhoneE164()) : null;
        String summaryJson = buildSanitizedSummary(event);
        try {
            WebhookEventEntity saved = webhookEventRepository.saveAndFlush(new WebhookEventEntity(
                    UUID.randomUUID(),
                    event.providerEventId(),
                    event.eventType(),
                    senderHash,
                    event.eventTimestamp(),
                    summaryJson,
                    Instant.now()));
            return Optional.of(saved.getId());
        } catch (DataIntegrityViolationException ex) {
            return Optional.empty();
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markProcessed(UUID eventRecordId) {
        webhookEventRepository.findById(eventRecordId).ifPresent(e -> {
            e.markProcessed(Instant.now());
            webhookEventRepository.save(e);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markIgnoredOutOfOrder(UUID eventRecordId) {
        webhookEventRepository.findById(eventRecordId).ifPresent(e -> {
            e.markIgnoredOutOfOrder(Instant.now());
            webhookEventRepository.save(e);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(UUID eventRecordId, String errorCode) {
        webhookEventRepository.findById(eventRecordId).ifPresent(e -> {
            e.markFailed(errorCode, Instant.now());
            webhookEventRepository.save(e);
        });
    }

    private String buildSanitizedSummary(MetaWebhookParser.ParsedWebhookEvent event) {
        Map<String, Object> safe = new LinkedHashMap<>();
        safe.put("eventType", event.eventType().name());
        if (event.message() != null) {
            safe.put("messageKind", event.message().kind());
            safe.put(
                    "hasMedia",
                    event.message().mediaId() != null
                            && !event.message().mediaId().isBlank());
            safe.put("hasLocation", event.message().latitude() != null);
        }
        if (event.deliveryStatus() != null) {
            safe.put("deliveryStatus", event.deliveryStatus().status());
        }
        try {
            return objectMapper.writeValueAsString(safe);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }
}
