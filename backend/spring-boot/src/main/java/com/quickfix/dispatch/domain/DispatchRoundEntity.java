package com.quickfix.dispatch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dispatch_rounds")
public class DispatchRoundEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "service_request_id", nullable = false, updatable = false)
    private UUID serviceRequestId;

    @Column(name = "round_number", nullable = false, updatable = false)
    private int roundNumber;

    @Column(name = "wave_number", nullable = false, updatable = false)
    private int waveNumber;

    @Column(name = "min_radius_km", nullable = false, updatable = false)
    private int minRadiusKm;

    @Column(name = "max_radius_km", nullable = false, updatable = false)
    private int maxRadiusKm;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private DispatchRoundStatus status;

    @Column(name = "dispatch_policy_id")
    private UUID dispatchPolicyId;

    @Column(name = "dispatch_policy_version")
    private Integer dispatchPolicyVersion;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "offers_sent_count", nullable = false)
    private int offersSentCount;

    protected DispatchRoundEntity() {}

    @SuppressWarnings("checkstyle:ParameterNumber")
    public DispatchRoundEntity(
            UUID id,
            UUID serviceRequestId,
            int roundNumber,
            int waveNumber,
            int minRadiusKm,
            int maxRadiusKm,
            DispatchRoundStatus status,
            UUID dispatchPolicyId,
            Integer dispatchPolicyVersion,
            Instant startedAt,
            Instant expiresAt,
            int offersSentCount) {
        this.id = id;
        this.serviceRequestId = serviceRequestId;
        this.roundNumber = roundNumber;
        this.waveNumber = waveNumber;
        this.minRadiusKm = minRadiusKm;
        this.maxRadiusKm = maxRadiusKm;
        this.status = status;
        this.dispatchPolicyId = dispatchPolicyId;
        this.dispatchPolicyVersion = dispatchPolicyVersion;
        this.startedAt = startedAt;
        this.expiresAt = expiresAt;
        this.offersSentCount = offersSentCount;
        if (status != DispatchRoundStatus.ACTIVE) {
            this.completedAt = startedAt;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getServiceRequestId() {
        return serviceRequestId;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public int getWaveNumber() {
        return waveNumber;
    }

    public int getMinRadiusKm() {
        return minRadiusKm;
    }

    public int getMaxRadiusKm() {
        return maxRadiusKm;
    }

    public DispatchRoundStatus getStatus() {
        return status;
    }

    public UUID getDispatchPolicyId() {
        return dispatchPolicyId;
    }

    public Integer getDispatchPolicyVersion() {
        return dispatchPolicyVersion;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public int getOffersSentCount() {
        return offersSentCount;
    }

    public void markAccepted(Instant now) {
        this.status = DispatchRoundStatus.ACCEPTED;
        this.completedAt = now;
    }

    public void markExpired(Instant now) {
        this.status = DispatchRoundStatus.EXPIRED;
        this.completedAt = now;
    }

    public void markCancelled(Instant now) {
        this.status = DispatchRoundStatus.CANCELLED;
        this.completedAt = now;
    }

    public void markExhausted(Instant now) {
        this.status = DispatchRoundStatus.EXHAUSTED;
        this.completedAt = now;
    }
}
