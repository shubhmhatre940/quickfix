package com.quickfix.catalogue.domain;

import com.quickfix.catalogue.api.LabelEntityType;
import com.quickfix.catalogue.api.TranslationReviewStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "localised_labels")
public class LocalisedLabelEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 30)
    private LabelEntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(name = "language_code", nullable = false, length = 10)
    private String languageCode;

    @Column(name = "label_text", nullable = false)
    private String labelText;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "translation_review_status", nullable = false, length = 20)
    private TranslationReviewStatus translationReviewStatus;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected LocalisedLabelEntity() {}

    public LocalisedLabelEntity(
            UUID id,
            LabelEntityType entityType,
            UUID entityId,
            String languageCode,
            String labelText,
            String description,
            TranslationReviewStatus translationReviewStatus,
            UUID updatedBy,
            Instant now) {
        this.id = id;
        this.entityType = entityType;
        this.entityId = entityId;
        this.languageCode = languageCode;
        this.labelText = labelText;
        this.description = description;
        this.translationReviewStatus = translationReviewStatus;
        this.updatedBy = updatedBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public LabelEntityType getEntityType() {
        return entityType;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public String getLabelText() {
        return labelText;
    }

    public String getDescription() {
        return description;
    }

    public TranslationReviewStatus getTranslationReviewStatus() {
        return translationReviewStatus;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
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

    public void updateText(
            String labelText, String description, TranslationReviewStatus reviewStatus, UUID updatedBy, Instant now) {
        this.labelText = labelText;
        this.description = description;
        this.translationReviewStatus = reviewStatus;
        if (reviewStatus == TranslationReviewStatus.REVIEWED) {
            this.reviewedBy = updatedBy;
            this.reviewedAt = now;
        }
        this.updatedBy = updatedBy;
        this.updatedAt = now;
    }

    public void updateReviewStatus(TranslationReviewStatus reviewStatus, UUID reviewerId, Instant now) {
        this.translationReviewStatus = reviewStatus;
        if (reviewStatus == TranslationReviewStatus.REVIEWED) {
            this.reviewedBy = reviewerId;
            this.reviewedAt = now;
        } else {
            this.reviewedBy = null;
            this.reviewedAt = null;
        }
        this.updatedBy = reviewerId;
        this.updatedAt = now;
    }
}
