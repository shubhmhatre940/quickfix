package com.quickfix.catalogue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "service_categories")
public class ServiceCategoryEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "slug", nullable = false, unique = true, length = 80)
    private String slug;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "icon_key", length = 80)
    private String iconKey;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ServiceCategoryEntity() {}

    public ServiceCategoryEntity(
            UUID id,
            String slug,
            int displayOrder,
            boolean active,
            String iconKey,
            int version,
            UUID updatedBy,
            Instant now) {
        this.id = id;
        this.slug = slug;
        this.displayOrder = displayOrder;
        this.active = active;
        this.iconKey = iconKey;
        this.version = version;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public boolean isActive() {
        return active;
    }

    public String getIconKey() {
        return iconKey;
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

    public void update(int displayOrder, boolean active, String iconKey, UUID updatedBy, Instant now) {
        this.displayOrder = displayOrder;
        this.active = active;
        this.iconKey = iconKey;
        this.version = this.version + 1;
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }

    public void deactivate(UUID updatedBy, Instant now) {
        this.active = false;
        this.version = this.version + 1;
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }
}
