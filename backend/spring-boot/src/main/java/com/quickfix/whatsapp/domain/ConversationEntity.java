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
@Table(name = "conversations")
public class ConversationEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "phone_e164", nullable = false, unique = true, length = 20)
    private String phoneE164;

    @Column(name = "sender_role", nullable = false, length = 30)
    private String senderRole;

    @Column(name = "customer_id")
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 50)
    private ConversationState state;

    @Column(name = "language", nullable = false, length = 10)
    private String language;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "context_json", nullable = false, columnDefinition = "jsonb")
    private String contextJson;

    @Column(name = "last_inbound_at")
    private Instant lastInboundAt;

    @Column(name = "last_inbound_event_ts")
    private Instant lastInboundEventTs;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ConversationEntity() {}

    public ConversationEntity(
            UUID id,
            String phoneE164,
            String senderRole,
            UUID customerId,
            ConversationState state,
            String language,
            Instant now,
            Instant expiresAt) {
        this.id = id;
        this.phoneE164 = phoneE164;
        this.senderRole = senderRole;
        this.customerId = customerId;
        this.state = state;
        this.language = language != null ? language : "en";
        this.contextJson = "{}";
        this.lastInboundAt = now;
        this.expiresAt = expiresAt;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void syncRoleAndCustomer(String senderRole, UUID customerId) {
        this.senderRole = senderRole;
        this.customerId = customerId;
    }

    public void transition(ConversationState nextState, String nextContextJson, Instant now, Instant nextExpiresAt) {
        this.state = nextState;
        this.contextJson = nextContextJson != null ? nextContextJson : "{}";
        this.expiresAt = nextExpiresAt;
        this.updatedAt = now;
    }

    public void updateLanguage(String language, Instant now) {
        this.language = language;
        this.updatedAt = now;
    }

    public void touchInbound(Instant receivedAt, Instant providerEventTs) {
        this.lastInboundAt = receivedAt;
        if (providerEventTs != null
                && (this.lastInboundEventTs == null || providerEventTs.isAfter(this.lastInboundEventTs))) {
            this.lastInboundEventTs = providerEventTs;
        }
        this.updatedAt = receivedAt;
    }

    public boolean isWithinCustomerServiceWindow(Instant now, int windowHours) {
        return lastInboundAt != null && !now.isAfter(lastInboundAt.plusSeconds(windowHours * 3600L));
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && now.isAfter(expiresAt);
    }

    public UUID getId() {
        return id;
    }

    public String getPhoneE164() {
        return phoneE164;
    }

    public String getSenderRole() {
        return senderRole;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public ConversationState getState() {
        return state;
    }

    public String getLanguage() {
        return language;
    }

    public String getContextJson() {
        return contextJson;
    }

    public Instant getLastInboundAt() {
        return lastInboundAt;
    }

    public Instant getLastInboundEventTs() {
        return lastInboundEventTs;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public long getVersion() {
        return version;
    }
}
