package com.quickfix.pricing.domain;

import com.quickfix.pricing.api.CommissionScopeType;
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
@Table(name = "commission_rules")
public class CommissionRuleEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 30, updatable = false)
    private CommissionScopeType scopeType;

    @Column(name = "scope_category_id", updatable = false)
    private UUID scopeCategoryId;

    @Column(name = "scope_service_id", updatable = false)
    private UUID scopeServiceId;

    @Column(name = "scope_technician_id", updatable = false)
    private UUID scopeTechnicianId;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Column(name = "rate_bps", nullable = false, updatable = false)
    private int rateBps;

    @Column(name = "min_allowed_bps", nullable = false, updatable = false)
    private int minAllowedBps;

    @Column(name = "max_allowed_bps", nullable = false, updatable = false)
    private int maxAllowedBps;

    @Column(name = "repeat_rate_bps", updatable = false)
    private Integer repeatRateBps;

    @Column(name = "include_visit_fee_in_base", nullable = false, updatable = false)
    private boolean includeVisitFeeInBase;

    @Column(name = "include_materials_in_base", nullable = false, updatable = false)
    private boolean includeMaterialsInBase;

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

    protected CommissionRuleEntity() {}

    public CommissionRuleEntity(
            UUID id,
            CommissionScopeType scopeType,
            UUID scopeCategoryId,
            UUID scopeServiceId,
            UUID scopeTechnicianId,
            int version,
            int rateBps,
            int minAllowedBps,
            int maxAllowedBps,
            Integer repeatRateBps,
            boolean includeVisitFeeInBase,
            boolean includeMaterialsInBase,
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
        this.scopeType = scopeType;
        this.scopeCategoryId = scopeCategoryId;
        this.scopeServiceId = scopeServiceId;
        this.scopeTechnicianId = scopeTechnicianId;
        this.version = version;
        this.rateBps = rateBps;
        this.minAllowedBps = minAllowedBps;
        this.maxAllowedBps = maxAllowedBps;
        this.repeatRateBps = repeatRateBps;
        this.includeVisitFeeInBase = includeVisitFeeInBase;
        this.includeMaterialsInBase = includeMaterialsInBase;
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

    public CommissionScopeType getScopeType() {
        return scopeType;
    }

    public UUID getScopeCategoryId() {
        return scopeCategoryId;
    }

    public UUID getScopeServiceId() {
        return scopeServiceId;
    }

    public UUID getScopeTechnicianId() {
        return scopeTechnicianId;
    }

    public int getVersion() {
        return version;
    }

    public int getRateBps() {
        return rateBps;
    }

    public int getMinAllowedBps() {
        return minAllowedBps;
    }

    public int getMaxAllowedBps() {
        return maxAllowedBps;
    }

    public Integer getRepeatRateBps() {
        return repeatRateBps;
    }

    public boolean isIncludeVisitFeeInBase() {
        return includeVisitFeeInBase;
    }

    public boolean isIncludeMaterialsInBase() {
        return includeMaterialsInBase;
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
