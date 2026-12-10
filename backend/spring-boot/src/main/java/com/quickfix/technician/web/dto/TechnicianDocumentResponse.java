package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.DocumentReviewStatus;
import com.quickfix.technician.api.DocumentType;
import java.time.Instant;
import java.util.UUID;

public record TechnicianDocumentResponse(
        UUID id,
        DocumentType documentType,
        String originalFilename,
        String contentType,
        long sizeBytes,
        String sha256Checksum,
        DocumentReviewStatus reviewStatus,
        String reviewNote,
        String reviewedByName,
        Instant reviewedAt,
        boolean syntheticTestFile,
        Instant uploadedAt) {}
