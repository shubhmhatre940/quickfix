package com.quickfix.pricing.domain;

import com.quickfix.pricing.api.CancellationActorType;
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
@Table(name = "cancellation_policies")
public class CancellationPolicyEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, length = 30, updatable = false)
    private CancellationActorType actorType;

    @Column(name = "service_id", updatable = false)
    private UUID serviceId;

    @Column(name = "area_id", updatable = false)
    private UUID areaId;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Column(name = "fee_enabled", nullable = false, updatable = false)
    private boolean feeEnabled;

    @Column(name = "free_window_minutes", nullable = false, updatable = false)
    private int freeWindowMinutes;

    @Column(name = "no_show_wait_minutes", nullable = false, updatable = false)
    private int noShowWaitMinutes;

    @Column(name = "late_fee_paise", nullable = false, updatable = false)
    private long lateFeePaise;

    @Column(name = "late_fee_bps_of_visit_fee", nullable = false, updatable = false)
    private int lateFeeBpsOfVisitFee;

    @Column(name = "collection_mode", nullable = false, length = 30, updatable = false)
    private String collectionMode;

    @Column(name = "tech_cancel_review_threshold", updatable = false)
    private Integer techCancelReviewThreshold;

    @Column(name = "tech_cancel_review_window_days", updatable = false)
    private Integer techCancelReviewWindowDays;

    @Column(name = "notification_text", nullable = false, updatable = false)
    private String notificationText;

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

    protected CancellationPolicyEntity() {}

    public CancellationPolicyEntity(
            UUID id,
            CancellationActorType actorType,
            UUID serviceId,
            UUID areaId,
            int version,
            boolean feeEnabled,
            int freeWindowMinutes,
            int noShowWaitMinutes,
            long lateFeePaise,
            int lateFeeBpsOfVisitFee,
            String collectionMode,
            Integer techCancelReviewThreshold,
            Integer techCancelReviewWindowDays,
            String notificationText,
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
        this.actorType = actorType;
        this.serviceId = serviceId;
        this.areaId = areaId;
        this.version = version;
        this.feeEnabled = feeEnabled;
        this.freeWindowMinutes = freeWindowMinutes;
        this.noShowWaitMinutes = noShowWaitMinutes;
        this.lateFeePaise = lateFeePaise;
        this.lateFeeBpsOfVisitFee = lateFeeBpsOfVisitFee;
        this.collectionMode = collectionMode;
        this.techCancelReviewThreshold = techCancelReviewThreshold;
        this.techCancelReviewWindowDays = techCancelReviewWindowDays;
        this.notificationText = notificationText;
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

    public CancellationActorType getActorType() {
        return actorType;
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

    public boolean isFeeEnabled() {
        return feeEnabled;
    }

    public int getFreeWindowMinutes() {
        return freeWindowMinutes;
    }

    public int getNoShowWaitMinutes() {
        return noShowWaitMinutes;
    }

    public long getLateFeePaise() {
        return lateFeePaise;
    }

    public int getLateFeeBpsOfVisitFee() {
        return lateFeeBpsOfVisitFee;
    }

    public String getCollectionMode() {
        return collectionMode;
    }

    public Integer getTechCancelReviewThreshold() {
        return techCancelReviewThreshold;
    }

    public Integer getTechCancelReviewWindowDays() {
        return techCancelReviewWindowDays;
    }

    public String getNotificationText() {
        return notificationText;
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
