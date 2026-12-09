package com.quickfix.catalogue.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "services")
public class ServiceEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "slug", nullable = false, unique = true, length = 80)
    private String slug;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "quote_policy", nullable = false, length = 40)
    private String quotePolicy;

    @Column(name = "required_skill", nullable = false, length = 80)
    private String requiredSkill;

    @Column(name = "referenced_by_history", nullable = false)
    private boolean referencedByHistory;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ServiceEntity() {}

    public ServiceEntity(
            UUID id,
            UUID categoryId,
            String slug,
            int displayOrder,
            boolean active,
            String quotePolicy,
            String requiredSkill,
            int version,
            UUID updatedBy,
            Instant now) {
        this.id = id;
        this.categoryId = categoryId;
        this.slug = slug;
        this.displayOrder = displayOrder;
        this.active = active;
        this.quotePolicy = quotePolicy;
        this.requiredSkill = requiredSkill;
        this.referencedByHistory = false;
        this.version = version;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCategoryId() {
        return categoryId;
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

    public String getQuotePolicy() {
        return quotePolicy;
    }

    public String getRequiredSkill() {
        return requiredSkill;
    }

    public boolean isReferencedByHistory() {
        return referencedByHistory;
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
            UUID categoryId,
            int displayOrder,
            boolean active,
            String quotePolicy,
            String requiredSkill,
            UUID updatedBy,
            Instant now) {
        this.categoryId = categoryId;
        this.displayOrder = displayOrder;
        this.active = active;
        this.quotePolicy = quotePolicy;
        this.requiredSkill = requiredSkill;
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
