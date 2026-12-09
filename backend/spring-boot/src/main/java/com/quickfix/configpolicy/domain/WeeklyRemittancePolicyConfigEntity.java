package com.quickfix.configpolicy.domain;

import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "weekly_remittance_policy_configs")
public class WeeklyRemittancePolicyConfigEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Enumerated(EnumType.STRING)
    @Column(name = "cutoff_day", nullable = false, length = 16, updatable = false)
    private DayOfWeek cutoffDay;

    @Enumerated(EnumType.STRING)
    @Column(name = "statement_day", nullable = false, length = 16, updatable = false)
    private DayOfWeek statementDay;

    @Enumerated(EnumType.STRING)
    @Column(name = "due_day", nullable = false, length = 16, updatable = false)
    private DayOfWeek dueDay;

    @Column(name = "grace_period_days", nullable = false, updatable = false)
    private int gracePeriodDays;

    @Column(name = "require_admin_review_before_pause", nullable = false, updatable = false)
    private boolean requireAdminReviewBeforePause;

    @Column(name = "exclude_disputed_from_pause", nullable = false, updatable = false)
    private boolean excludeDisputedFromPause;

    @Column(name = "official_upi_id_placeholder", nullable = false, length = 120, updatable = false)
    private String officialUpiIdPlaceholder;

    @Column(name = "official_bank_note", nullable = false, updatable = false)
    private String officialBankNote;

    @Column(name = "is_placeholder", nullable = false, updatable = false)
    private boolean placeholder;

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

    protected WeeklyRemittancePolicyConfigEntity() {}

    public WeeklyRemittancePolicyConfigEntity(
            UUID id,
            int version,
            DayOfWeek cutoffDay,
            DayOfWeek statementDay,
            DayOfWeek dueDay,
            int gracePeriodDays,
            boolean requireAdminReviewBeforePause,
            boolean excludeDisputedFromPause,
            String officialUpiIdPlaceholder,
            String officialBankNote,
            boolean placeholder,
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
        this.cutoffDay = cutoffDay;
        this.statementDay = statementDay;
        this.dueDay = dueDay;
        this.gracePeriodDays = gracePeriodDays;
        this.requireAdminReviewBeforePause = requireAdminReviewBeforePause;
        this.excludeDisputedFromPause = excludeDisputedFromPause;
        this.officialUpiIdPlaceholder = officialUpiIdPlaceholder;
        this.officialBankNote = officialBankNote;
        this.placeholder = placeholder;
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

    public DayOfWeek getCutoffDay() {
        return cutoffDay;
    }

    public DayOfWeek getStatementDay() {
        return statementDay;
    }

    public DayOfWeek getDueDay() {
        return dueDay;
    }

    public int getGracePeriodDays() {
        return gracePeriodDays;
    }

    public boolean isRequireAdminReviewBeforePause() {
        return requireAdminReviewBeforePause;
    }

    public boolean isExcludeDisputedFromPause() {
        return excludeDisputedFromPause;
    }

    public String getOfficialUpiIdPlaceholder() {
        return officialUpiIdPlaceholder;
    }

    public String getOfficialBankNote() {
        return officialBankNote;
    }

    public boolean isPlaceholder() {
        return placeholder;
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
