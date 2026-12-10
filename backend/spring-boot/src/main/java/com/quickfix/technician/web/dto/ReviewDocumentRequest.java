package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.DocumentReviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewDocumentRequest(
        @NotNull DocumentReviewStatus reviewStatus, @NotBlank @Size(min = 3, max = 500) String reviewNote) {}
