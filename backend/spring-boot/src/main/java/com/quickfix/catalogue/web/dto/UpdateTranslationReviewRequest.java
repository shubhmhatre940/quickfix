package com.quickfix.catalogue.web.dto;

import com.quickfix.catalogue.api.TranslationReviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTranslationReviewRequest(
        @NotNull TranslationReviewStatus reviewStatus, @NotBlank @Size(min = 3, max = 500) String changeReason) {}
