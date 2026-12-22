package com.quickfix.whatsapp.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "whatsapp_outbox_messages")
public class WhatsAppOutboxMessageEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "conversation_id")
    private UUID conversationId;

    @Column(name = "recipient_phone_e164", nullable = false, length = 20)
    private String recipientPhoneE164;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_kind", nullable = false, length = 30)
    private OutboxMessageKind messageKind;

    @Column(name = "template_key", length = 60)
    private String templateKey;

    @Column(name = "language_code", nullable = false, length = 10)
    private String languageCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_json", nullable = false, columnDefinition = "jsonb")
    private String payloadJson;

    @Column(name = "requires_template_outside_window", nullable = false)
    private boolean requiresTemplateOutsideWindow;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private OutboxStatus status;

    @Column(name = "provider_message_id", length = 160)
    private String providerMessageId;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "next_retry_at", nullable = false)
    private Instant nextRetryAt;

    @Column(name = "last_error", length = 255)
    private String lastError;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "source_event_id", length = 160)
    private String sourceEventId;

    @Column(name = "reply_seq", nullable = false)
    private int replySeq;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WhatsAppOutboxMessageEntity() {}

    public WhatsAppOutboxMessageEntity(
            UUID id,
            UUID conversationId,
            String recipientPhoneE164,
            OutboxMessageKind messageKind,
            String templateKey,
            String languageCode,
            String payloadJson,
            boolean requiresTemplateOutsideWindow,
            int maxAttempts,
            Instant now) {
        this.id = id;
        this.conversationId = conversationId;
        this.recipientPhoneE164 = recipientPhoneE164;
        this.messageKind = messageKind;
        this.templateKey = templateKey;
        this.languageCode = languageCode != null ? languageCode : "en";
        this.payloadJson = payloadJson;
        this.requiresTemplateOutsideWindow = requiresTemplateOutsideWindow;
        this.status = OutboxStatus.PENDING;
        this.attemptCount = 0;
        this.maxAttempts = maxAttempts;
        this.nextRetryAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public WhatsAppOutboxMessageEntity(
            UUID id,
            UUID conversationId,
            String recipientPhoneE164,
            OutboxMessageKind messageKind,
            String templateKey,
            String languageCode,
            String payloadJson,
            boolean requiresTemplateOutsideWindow,
            int maxAttempts,
            String sourceEventId,
            int replySeq,
            Instant now) {
        this(
                id,
                conversationId,
                recipientPhoneE164,
                messageKind,
                templateKey,
                languageCode,
                payloadJson,
                requiresTemplateOutsideWindow,
                maxAttempts,
                now);
        this.sourceEventId = sourceEventId;
        this.replySeq = replySeq;
    }

    public boolean markProcessing(Instant now) {
        if (this.status != OutboxStatus.PENDING || this.providerMessageId != null) {
            return false;
        }
        this.status = OutboxStatus.PROCESSING;
        this.claimedAt = now;
        this.updatedAt = now;
        return true;
    }

    public void markSent(String providerMessageId, Instant now) {
        this.attemptCount += 1;
        this.providerMessageId = providerMessageId;
        this.status = OutboxStatus.SENT;
        this.claimedAt = null;
        this.sentAt = now;
        this.lastError = null;
        this.updatedAt = now;
    }

    public void recordAttemptFailure(String errorMessage, long baseBackoffSeconds, Instant now) {
        this.attemptCount += 1;
        this.claimedAt = null;
        this.lastError =
                errorMessage != null && errorMessage.length() > 255 ? errorMessage.substring(0, 255) : errorMessage;
        this.updatedAt = now;
        if (this.attemptCount >= this.maxAttempts) {
            this.status = OutboxStatus.DEAD_LETTER;
        } else {
            long delaySeconds = baseBackoffSeconds * (1L << Math.min(this.attemptCount - 1, 10));
            this.status = OutboxStatus.PENDING;
            this.nextRetryAt = now.plusSeconds(delaySeconds);
        }
    }

    public void markAmbiguousTimeout(String reason, Instant now) {
        this.attemptCount += 1;
        this.claimedAt = null;
        this.status = OutboxStatus.FAILED;
        this.lastError = reason != null && reason.length() > 255 ? reason.substring(0, 255) : reason;
        this.updatedAt = now;
    }

    public void markDeadLetter(String reason, Instant now) {
        this.claimedAt = null;
        this.status = OutboxStatus.DEAD_LETTER;
        this.lastError = reason != null && reason.length() > 255 ? reason.substring(0, 255) : reason;
        this.updatedAt = now;
    }

    public void applyDeliveryStatus(String providerStatus, Instant eventTime) {
        Instant ts = eventTime != null ? eventTime : Instant.now();
        if (providerStatus == null) {
            return;
        }
        switch (providerStatus.toLowerCase()) {
            case "sent" -> {
                if (this.status == OutboxStatus.PENDING) {
                    this.status = OutboxStatus.SENT;
                }
                if (this.sentAt == null) {
                    this.sentAt = ts;
                }
            }
            case "delivered" -> {
                if (this.status != OutboxStatus.READ) {
                    this.status = OutboxStatus.DELIVERED;
                }
                this.deliveredAt = ts;
            }
            case "read" -> {
                this.status = OutboxStatus.READ;
                if (this.deliveredAt == null) {
                    this.deliveredAt = ts;
                }
                this.readAt = ts;
            }
            case "failed" -> {
                this.status = OutboxStatus.FAILED;
                this.lastError = "Provider reported delivery failure";
            }
            default -> {
                // Ignore unknown provider status values
            }
        }
        this.updatedAt = ts;
    }

    public UUID getId() {
        return id;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public String getRecipientPhoneE164() {
        return recipientPhoneE164;
    }

    public OutboxMessageKind getMessageKind() {
        return messageKind;
    }

    public String getTemplateKey() {
        return templateKey;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public String getPayloadJson() {
        return payloadJson;
    }

    public boolean isRequiresTemplateOutsideWindow() {
        return requiresTemplateOutsideWindow;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public String getProviderMessageId() {
        return providerMessageId;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public Instant getNextRetryAt() {
        return nextRetryAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public Instant getClaimedAt() {
        return claimedAt;
    }

    public String getSourceEventId() {
        return sourceEventId;
    }

    public int getReplySeq() {
        return replySeq;
    }
}
