package com.quickfix.technician.domain;

import com.quickfix.technician.api.SkillLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_skills")
public class TechnicianSkillEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "service_id", nullable = false, updatable = false)
    private UUID serviceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "skill_level", nullable = false, length = 30)
    private SkillLevel skillLevel;

    @Column(name = "verified", nullable = false)
    private boolean verified;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TechnicianSkillEntity() {}

    public TechnicianSkillEntity(UUID id, UUID technicianId, UUID serviceId, SkillLevel skillLevel, Instant now) {
        this.id = id;
        this.technicianId = technicianId;
        this.serviceId = serviceId;
        this.skillLevel = skillLevel;
        this.verified = false;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public SkillLevel getSkillLevel() {
        return skillLevel;
    }

    public boolean isVerified() {
        return verified;
    }

    public UUID getVerifiedBy() {
        return verifiedBy;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setSkillLevel(SkillLevel skillLevel) {
        this.skillLevel = skillLevel;
    }

    public void setVerification(boolean verified, UUID adminUserId, Instant now) {
        this.verified = verified;
        this.verifiedBy = verified ? adminUserId : null;
        this.verifiedAt = verified ? now : null;
    }
}
