package com.quickfix.catalogue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "service_areas")
public class ServiceAreaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 60)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "locality", nullable = false, length = 120)
    private String locality;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Column(name = "state", nullable = false, length = 80)
    private String state;

    @Column(name = "pincode", nullable = false, length = 12)
    private String pincode;

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ServiceAreaEntity() {}

    public ServiceAreaEntity(
            UUID id,
            String code,
            String name,
            String locality,
            String city,
            String state,
            String pincode,
            String timezone,
            boolean active,
            int version,
            UUID updatedBy,
            Instant now) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.locality = locality;
        this.city = city;
        this.state = state;
        this.pincode = pincode;
        this.timezone = timezone;
        this.active = active;
        this.version = version;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getLocality() {
        return locality;
    }

    public String getCity() {
        return city;
    }

    public String getState() {
        return state;
    }

    public String getPincode() {
        return pincode;
    }

    public String getTimezone() {
        return timezone;
    }

    public boolean isActive() {
        return active;
    }

    public int getVersion() {
        return version;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void update(
            String name,
            String locality,
            String city,
            String state,
            String pincode,
            String timezone,
            boolean active,
            UUID updatedBy,
            Instant now) {
        this.name = name;
        this.locality = locality;
        this.city = city;
        this.state = state;
        this.pincode = pincode;
        this.timezone = timezone;
        this.active = active;
        this.version = this.version + 1;
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }
}
