package com.quickfix.catalogue.web.dto;

import com.quickfix.catalogue.api.TranslationReviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LocalisedLabelInput(
        @NotBlank @Pattern(regexp = "^(en|hi|mr)$", message = "Language must be one of en, hi, mr") String languageCode,
        @NotBlank @Size(max = 200) String labelText,
        @Size(max = 500) String description,
        TranslationReviewStatus translationReviewStatus) {}
