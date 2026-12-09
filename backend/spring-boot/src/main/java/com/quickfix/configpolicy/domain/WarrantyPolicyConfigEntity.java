package com.quickfix.configpolicy.domain;

import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "warranty_policy_configs")
public class WarrantyPolicyConfigEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "service_id", updatable = false)
    private UUID serviceId;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Column(name = "duration_days", nullable = false, updatable = false)
    private int durationDays;

    @Column(name = "claim_window_days", nullable = false, updatable = false)
    private int claimWindowDays;

    @Column(name = "covered_scope", nullable = false, updatable = false)
    private String coveredScope;

    @Column(name = "exclusions", nullable = false, updatable = false)
    private String exclusions;

    @Column(name = "is_placeholder_text", nullable = false, updatable = false)
    private boolean placeholderText;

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

    protected WarrantyPolicyConfigEntity() {}

    public WarrantyPolicyConfigEntity(
            UUID id,
            UUID serviceId,
            int version,
            int durationDays,
            int claimWindowDays,
            String coveredScope,
            String exclusions,
            boolean placeholderText,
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
        this.serviceId = serviceId;
        this.version = version;
        this.durationDays = durationDays;
        this.claimWindowDays = claimWindowDays;
        this.coveredScope = coveredScope;
        this.exclusions = exclusions;
        this.placeholderText = placeholderText;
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

    public UUID getServiceId() {
        return serviceId;
    }

    public int getVersion() {
        return version;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public int getClaimWindowDays() {
        return claimWindowDays;
    }

    public String getCoveredScope() {
        return coveredScope;
    }

    public String getExclusions() {
        return exclusions;
    }

    public boolean isPlaceholderText() {
        return placeholderText;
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
