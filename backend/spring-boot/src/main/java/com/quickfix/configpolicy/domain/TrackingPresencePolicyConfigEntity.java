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
@Table(name = "tracking_presence_policy_configs")
public class TrackingPresencePolicyConfigEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Column(name = "tracking_model", nullable = false, length = 30, updatable = false)
    private String trackingModel;

    @Column(name = "waiting_interval_seconds", nullable = false, updatable = false)
    private int waitingIntervalSeconds;

    @Column(name = "en_route_interval_seconds", nullable = false, updatable = false)
    private int enRouteIntervalSeconds;

    @Column(name = "stale_threshold_seconds", nullable = false, updatable = false)
    private int staleThresholdSeconds;

    @Column(name = "degraded_accuracy_meters", nullable = false, updatable = false)
    private int degradedAccuracyMeters;

    @Column(name = "max_acceptable_accuracy_meters", nullable = false, updatable = false)
    private int maxAcceptableAccuracyMeters;

    @Column(name = "max_timestamp_age_seconds", nullable = false, updatable = false)
    private int maxTimestampAgeSeconds;

    @Column(name = "max_future_skew_seconds", nullable = false, updatable = false)
    private int maxFutureSkewSeconds;

    @Column(name = "min_update_interval_seconds", nullable = false, updatable = false)
    private int minUpdateIntervalSeconds;

    @Column(name = "min_movement_meters", nullable = false, updatable = false)
    private int minMovementMeters;

    @Column(name = "online_session_duration_minutes", nullable = false, updatable = false)
    private int onlineSessionDurationMinutes;

    @Column(name = "raw_location_retention_days", nullable = false, updatable = false)
    private int rawLocationRetentionDays;

    @Column(name = "current_agreement_version", nullable = false, length = 60, updatable = false)
    private String currentAgreementVersion;

    @Column(name = "agreement_is_placeholder", nullable = false, updatable = false)
    private boolean agreementIsPlaceholder;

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

    protected TrackingPresencePolicyConfigEntity() {}

    public TrackingPresencePolicyConfigEntity(
            UUID id,
            int version,
            String trackingModel,
            int waitingIntervalSeconds,
            int enRouteIntervalSeconds,
            int staleThresholdSeconds,
            int degradedAccuracyMeters,
            int maxAcceptableAccuracyMeters,
            int maxTimestampAgeSeconds,
            int maxFutureSkewSeconds,
            int minUpdateIntervalSeconds,
            int minMovementMeters,
            int onlineSessionDurationMinutes,
            int rawLocationRetentionDays,
            String currentAgreementVersion,
            boolean agreementIsPlaceholder,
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
        this.trackingModel = trackingModel;
        this.waitingIntervalSeconds = waitingIntervalSeconds;
        this.enRouteIntervalSeconds = enRouteIntervalSeconds;
        this.staleThresholdSeconds = staleThresholdSeconds;
        this.degradedAccuracyMeters = degradedAccuracyMeters;
        this.maxAcceptableAccuracyMeters = maxAcceptableAccuracyMeters;
        this.maxTimestampAgeSeconds = maxTimestampAgeSeconds;
        this.maxFutureSkewSeconds = maxFutureSkewSeconds;
        this.minUpdateIntervalSeconds = minUpdateIntervalSeconds;
        this.minMovementMeters = minMovementMeters;
        this.onlineSessionDurationMinutes = onlineSessionDurationMinutes;
        this.rawLocationRetentionDays = rawLocationRetentionDays;
        this.currentAgreementVersion = currentAgreementVersion;
        this.agreementIsPlaceholder = agreementIsPlaceholder;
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

    public String getTrackingModel() {
        return trackingModel;
    }

    public int getWaitingIntervalSeconds() {
        return waitingIntervalSeconds;
    }

    public int getEnRouteIntervalSeconds() {
        return enRouteIntervalSeconds;
    }

    public int getStaleThresholdSeconds() {
        return staleThresholdSeconds;
    }

    public int getDegradedAccuracyMeters() {
        return degradedAccuracyMeters;
    }

    public int getMaxAcceptableAccuracyMeters() {
        return maxAcceptableAccuracyMeters;
    }

    public int getMaxTimestampAgeSeconds() {
        return maxTimestampAgeSeconds;
    }

    public int getMaxFutureSkewSeconds() {
        return maxFutureSkewSeconds;
    }

    public int getMinUpdateIntervalSeconds() {
        return minUpdateIntervalSeconds;
    }

    public int getMinMovementMeters() {
        return minMovementMeters;
    }

    public int getOnlineSessionDurationMinutes() {
        return onlineSessionDurationMinutes;
    }

    public int getRawLocationRetentionDays() {
        return rawLocationRetentionDays;
    }

    public String getCurrentAgreementVersion() {
        return currentAgreementVersion;
    }

    public boolean isAgreementIsPlaceholder() {
        return agreementIsPlaceholder;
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
