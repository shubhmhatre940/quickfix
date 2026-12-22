package com.quickfix.configpolicy.domain;

import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "dispatch_policy_configs")
public class DispatchPolicyConfigEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "waves_json", columnDefinition = "jsonb", nullable = false, updatable = false)
    private String wavesJson;

    @Column(name = "max_radius_km", nullable = false, updatable = false)
    private int maxRadiusKm;

    @Column(name = "offer_window_seconds", nullable = false, updatable = false)
    private int offerWindowSeconds;

    @Column(name = "batch_size", nullable = false, updatable = false)
    private int batchSize;

    @Column(name = "operating_start_local", nullable = false, updatable = false)
    private LocalTime operatingStartLocal;

    @Column(name = "operating_end_local", nullable = false, updatable = false)
    private LocalTime operatingEndLocal;

    @Column(name = "timezone", nullable = false, length = 64, updatable = false)
    private String timezone;

    @Column(name = "no_tech_fallback", nullable = false, length = 40, updatable = false)
    private String noTechFallback;

    @Column(name = "allow_offers_without_fresh_gps", nullable = false, updatable = false)
    private boolean allowOffersWithoutFreshGps;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_to", updatable = false)
    private Instant effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 30)
    private OperationalApprovalStatus approvalStatus;

    @Column(name = "requires_second_approver", nullable = false, updatable = false)
    private boolean requiresSecondApprover;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "change_reason", nullable = false, updatable = false)
    private String changeReason;

    @Column(name = "changed_by", updatable = false)
    private UUID changedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DispatchPolicyConfigEntity() {}

    @SuppressWarnings("checkstyle:ParameterNumber")
    public DispatchPolicyConfigEntity(
            UUID id,
            int version,
            String wavesJson,
            int maxRadiusKm,
            int offerWindowSeconds,
            int batchSize,
            LocalTime operatingStartLocal,
            LocalTime operatingEndLocal,
            String timezone,
            String noTechFallback,
            boolean allowOffersWithoutFreshGps,
            Instant effectiveFrom,
            Instant effectiveTo,
            OperationalApprovalStatus approvalStatus,
            boolean requiresSecondApprover,
            UUID approvedBy,
            Instant approvedAt,
            String changeReason,
            UUID changedBy,
            Instant createdAt) {
        this.id = id;
        this.version = version;
        this.wavesJson = wavesJson;
        this.maxRadiusKm = maxRadiusKm;
        this.offerWindowSeconds = offerWindowSeconds;
        this.batchSize = batchSize;
        this.operatingStartLocal = operatingStartLocal;
        this.operatingEndLocal = operatingEndLocal;
        this.timezone = timezone;
        this.noTechFallback = noTechFallback;
        this.allowOffersWithoutFreshGps = allowOffersWithoutFreshGps;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.approvalStatus = approvalStatus;
        this.requiresSecondApprover = requiresSecondApprover;
        this.approvedBy = approvedBy;
        this.approvedAt = approvedAt;
        this.changeReason = changeReason;
        this.changedBy = changedBy;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public int getVersion() {
        return version;
    }

    public String getWavesJson() {
        return wavesJson;
    }

    public int getMaxRadiusKm() {
        return maxRadiusKm;
    }

    public int getOfferWindowSeconds() {
        return offerWindowSeconds;
    }

    public int getBatchSize() {
        return batchSize;
    }

    public LocalTime getOperatingStartLocal() {
        return operatingStartLocal;
    }

    public LocalTime getOperatingEndLocal() {
        return operatingEndLocal;
    }

    public String getTimezone() {
        return timezone;
    }

    public String getNoTechFallback() {
        return noTechFallback;
    }

    public boolean isAllowOffersWithoutFreshGps() {
        return allowOffersWithoutFreshGps;
    }

    public Instant getEffectiveFrom() {
        return effectiveFrom;
    }

    public Instant getEffectiveTo() {
        return effectiveTo;
    }

    public OperationalApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    public boolean isRequiresSecondApprover() {
        return requiresSecondApprover;
    }

    public UUID getApprovedBy() {
        return approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public String getChangeReason() {
        return changeReason;
    }

    public UUID getChangedBy() {
        return changedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void approve(UUID approverId, Instant now) {
        this.approvalStatus = OperationalApprovalStatus.APPROVED;
        this.approvedBy = approverId;
        this.approvedAt = now;
    }
}
