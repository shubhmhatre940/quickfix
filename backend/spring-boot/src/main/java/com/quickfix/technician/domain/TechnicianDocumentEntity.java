package com.quickfix.technician.domain;

import com.quickfix.technician.api.DocumentReviewStatus;
import com.quickfix.technician.api.DocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_documents")
public class TechnicianDocumentEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 40, updatable = false)
    private DocumentType documentType;

    @Column(name = "storage_key", nullable = false, unique = true, length = 255, updatable = false)
    private String storageKey;

    @Column(name = "original_filename", nullable = false, length = 255, updatable = false)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 100, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(name = "sha256_checksum", nullable = false, length = 64, updatable = false)
    private String sha256Checksum;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 20)
    private DocumentReviewStatus reviewStatus;

    @Column(name = "review_note")
    private String reviewNote;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "is_synthetic_test_file", nullable = false, updatable = false)
    private boolean syntheticTestFile;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    protected TechnicianDocumentEntity() {}

    public TechnicianDocumentEntity(
            UUID id,
            UUID technicianId,
            DocumentType documentType,
            String storageKey,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String sha256Checksum,
            boolean syntheticTestFile,
            Instant uploadedAt) {
        this.id = id;
        this.technicianId = technicianId;
        this.documentType = documentType;
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256Checksum = sha256Checksum;
        this.reviewStatus = DocumentReviewStatus.PENDING;
        this.syntheticTestFile = syntheticTestFile;
        this.uploadedAt = uploadedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public DocumentType getDocumentType() {
        return documentType;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getSha256Checksum() {
        return sha256Checksum;
    }

    public DocumentReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public UUID getReviewedBy() {
        return reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public boolean isSyntheticTestFile() {
        return syntheticTestFile;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public void review(DocumentReviewStatus status, String note, UUID adminUserId, Instant now) {
        this.reviewStatus = status;
        this.reviewNote = note;
        this.reviewedBy = adminUserId;
        this.reviewedAt = now;
    }
}
