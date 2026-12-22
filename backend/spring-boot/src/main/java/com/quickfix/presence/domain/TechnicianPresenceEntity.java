package com.quickfix.presence.domain;

import com.quickfix.presence.api.LocationMode;
import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_presence")
public class TechnicianPresenceEntity {

    @Id
    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "is_online", nullable = false)
    private boolean online;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PresenceStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "location_state", nullable = false, length = 30)
    private LocationState locationState;

    @Column(name = "location_sharing_enabled", nullable = false)
    private boolean locationSharingEnabled;

    @Enumerated(EnumType.STRING)
    @Column(name = "location_mode", nullable = false, length = 20)
    private LocationMode locationMode;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "online_since")
    private Instant onlineSince;

    @Column(name = "online_until")
    private Instant onlineUntil;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "latest_accuracy_m")
    private Float latestAccuracyM;

    @Column(name = "latest_location_source", length = 30)
    private String latestLocationSource;

    @Column(name = "latest_location_at")
    private Instant latestLocationAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TechnicianPresenceEntity() {}

    public TechnicianPresenceEntity(UUID technicianId, Instant now) {
        this.technicianId = technicianId;
        this.online = false;
        this.status = PresenceStatus.OFFLINE;
        this.locationState = LocationState.STOPPED;
        this.locationSharingEnabled = false;
        this.locationMode = LocationMode.WAITING;
        this.updatedAt = now;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public boolean isOnline() {
        return online;
    }

    public PresenceStatus getStatus() {
        return status;
    }

    public LocationState getLocationState() {
        return locationState;
    }

    public boolean isLocationSharingEnabled() {
        return locationSharingEnabled;
    }

    public LocationMode getLocationMode() {
        return locationMode;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public Instant getOnlineSince() {
        return onlineSince;
    }

    public Instant getOnlineUntil() {
        return onlineUntil;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public Float getLatestAccuracyM() {
        return latestAccuracyM;
    }

    public String getLatestLocationSource() {
        return latestLocationSource;
    }

    public Instant getLatestLocationAt() {
        return latestLocationAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void goOnline(
            UUID sessionId,
            LocationState initialLocationState,
            float accuracyM,
            String source,
            Instant recordedAt,
            Instant onlineUntil,
            Instant now) {
        this.online = true;
        this.status = PresenceStatus.AVAILABLE;
        this.locationState = initialLocationState;
        this.locationSharingEnabled = true;
        this.locationMode = LocationMode.WAITING;
        this.sessionId = sessionId;
        this.onlineSince = now;
        this.onlineUntil = onlineUntil;
        this.lastSeenAt = now;
        this.latestAccuracyM = accuracyM;
        this.latestLocationSource = source;
        this.latestLocationAt = recordedAt;
        this.updatedAt = now;
    }

    public void renewSession(Instant newOnlineUntil, Instant now) {
        this.onlineUntil = newOnlineUntil;
        this.lastSeenAt = now;
        this.updatedAt = now;
    }

    public void transitionStatus(PresenceStatus nextStatus, Instant now) {
        this.status = nextStatus;
        this.lastSeenAt = now;
        this.updatedAt = now;
    }

    public void updateLocationMode(LocationMode mode, Instant now) {
        this.locationMode = mode;
        this.updatedAt = now;
    }

    public void recordFreshLocation(
            float accuracyM, String source, Instant recordedAt, LocationState nextLocationState, Instant now) {
        this.latestAccuracyM = accuracyM;
        this.latestLocationSource = source;
        this.latestLocationAt = recordedAt;
        this.locationState = nextLocationState;
        if (this.status == PresenceStatus.WAITING_FOR_LOCATION || this.status == PresenceStatus.LOCATION_STALE) {
            this.status = PresenceStatus.AVAILABLE;
        }
        this.lastSeenAt = now;
        this.updatedAt = now;
    }

    public void recordHeartbeatOnly(Instant now) {
        this.lastSeenAt = now;
        this.updatedAt = now;
    }

    public void markLocationIssue(LocationState issueState, Instant now) {
        this.locationState = issueState;
        if (this.online && this.status != PresenceStatus.SUSPENDED) {
            this.status = PresenceStatus.LOCATION_STALE;
        }
        this.updatedAt = now;
    }

    public void markStale(Instant now) {
        if (this.status != PresenceStatus.BUSY) {
            this.status = PresenceStatus.LOCATION_STALE;
        }
        this.locationState = LocationState.STALE;
        this.updatedAt = now;
    }

    public void goOffline(Instant now) {
        this.online = false;
        this.status = PresenceStatus.OFFLINE;
        this.locationState = LocationState.STOPPED;
        this.locationSharingEnabled = false;
        this.locationMode = LocationMode.WAITING;
        this.sessionId = null;
        this.onlineUntil = null;
        this.updatedAt = now;
    }

    public void suspend(Instant now) {
        this.online = false;
        this.status = PresenceStatus.SUSPENDED;
        this.locationState = LocationState.STOPPED;
        this.locationSharingEnabled = false;
        this.sessionId = null;
        this.onlineUntil = null;
        this.updatedAt = now;
    }
}
