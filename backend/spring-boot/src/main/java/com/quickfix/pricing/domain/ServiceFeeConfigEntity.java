package com.quickfix.pricing.domain;

import com.quickfix.pricing.api.PolicyApprovalStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "service_fee_configs")
public class ServiceFeeConfigEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "service_id", nullable = false, updatable = false)
    private UUID serviceId;

    @Column(name = "area_id", updatable = false)
    private UUID areaId;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Column(name = "visiting_fee_paise", nullable = false, updatable = false)
    private long visitingFeePaise;

    @Column(name = "enabled", nullable = false, updatable = false)
    private boolean enabled;

    @Column(name = "commissionable_flag", nullable = false, updatable = false)
    private boolean commissionable;

    @Column(name = "visit_fee_adjustable_in_quote", nullable = false, updatable = false)
    private boolean visitFeeAdjustableInQuote;

    @Column(name = "is_placeholder_fee", nullable = false, updatable = false)
    private boolean placeholderFee;

    @Column(name = "display_note", updatable = false)
    private String displayNote;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_to", updatable = false)
    private Instant effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 30)
    private PolicyApprovalStatus approvalStatus;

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

    protected ServiceFeeConfigEntity() {}

    public ServiceFeeConfigEntity(
            UUID id,
            UUID serviceId,
            UUID areaId,
            int version,
            long visitingFeePaise,
            boolean enabled,
            boolean commissionable,
            boolean visitFeeAdjustableInQuote,
            boolean placeholderFee,
            String displayNote,
            Instant effectiveFrom,
            Instant effectiveTo,
            PolicyApprovalStatus approvalStatus,
            boolean requiresSecondApprover,
            UUID approvedBy,
            Instant approvedAt,
            String changeReason,
            UUID changedBy,
            Instant createdAt) {
        this.id = id;
        this.serviceId = serviceId;
        this.areaId = areaId;
        this.version = version;
        this.visitingFeePaise = visitingFeePaise;
        this.enabled = enabled;
        this.commissionable = commissionable;
        this.visitFeeAdjustableInQuote = visitFeeAdjustableInQuote;
        this.placeholderFee = placeholderFee;
        this.displayNote = displayNote;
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

    public UUID getAreaId() {
        return areaId;
    }

    public int getVersion() {
        return version;
    }

    public long getVisitingFeePaise() {
        return visitingFeePaise;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isCommissionable() {
        return commissionable;
    }

    public boolean isVisitFeeAdjustableInQuote() {
        return visitFeeAdjustableInQuote;
    }

    public boolean isPlaceholderFee() {
        return placeholderFee;
    }

    public String getDisplayNote() {
        return displayNote;
    }

    public Instant getEffectiveFrom() {
        return effectiveFrom;
    }

    public Instant getEffectiveTo() {
        return effectiveTo;
    }

    public PolicyApprovalStatus getApprovalStatus() {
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
        this.approvalStatus = PolicyApprovalStatus.APPROVED;
        this.approvedBy = approverId;
        this.approvedAt = now;
    }
}
