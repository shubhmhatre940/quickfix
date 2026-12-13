package com.quickfix.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "webhook_events")
public class WebhookEventEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider_event_id", nullable = false, unique = true, length = 160)
    private String providerEventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private WebhookEventType eventType;

    @Column(name = "sender_phone_hash", length = 64)
    private String senderPhoneHash;

    @Column(name = "event_timestamp")
    private Instant eventTimestamp;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 30)
    private WebhookProcessingStatus processingStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_summary", nullable = false, columnDefinition = "jsonb")
    private String payloadSummary;

    @Column(name = "error_code", length = 80)
    private String errorCode;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected WebhookEventEntity() {}

    public WebhookEventEntity(
            UUID id,
            String providerEventId,
            WebhookEventType eventType,
            String senderPhoneHash,
            Instant eventTimestamp,
            String payloadSummary,
            Instant receivedAt) {
        this.id = id;
        this.providerEventId = providerEventId;
        this.eventType = eventType;
        this.senderPhoneHash = senderPhoneHash;
        this.eventTimestamp = eventTimestamp;
        this.processingStatus = WebhookProcessingStatus.RECEIVED;
        this.payloadSummary = payloadSummary != null ? payloadSummary : "{}";
        this.receivedAt = receivedAt;
    }

    public void markProcessing() {
        this.processingStatus = WebhookProcessingStatus.PROCESSING;
    }

    public void markProcessed(Instant now) {
        this.processingStatus = WebhookProcessingStatus.PROCESSED;
        this.processedAt = now;
    }

    public void markIgnoredOutOfOrder(Instant now) {
        this.processingStatus = WebhookProcessingStatus.IGNORED_OUT_OF_ORDER;
        this.processedAt = now;
    }

    public void markFailed(String errorCode, Instant now) {
        this.processingStatus = WebhookProcessingStatus.FAILED;
        this.errorCode = errorCode != null && errorCode.length() > 80 ? errorCode.substring(0, 80) : errorCode;
        this.processedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getProviderEventId() {
        return providerEventId;
    }

    public WebhookEventType getEventType() {
        return eventType;
    }

    public String getSenderPhoneHash() {
        return senderPhoneHash;
    }

    public Instant getEventTimestamp() {
        return eventTimestamp;
    }

    public WebhookProcessingStatus getProcessingStatus() {
        return processingStatus;
    }

    public String getPayloadSummary() {
        return payloadSummary;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
