package com.quickfix.catalogue.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateServiceRequest(
        @NotNull UUID categoryId,
        @NotBlank
                @Pattern(regexp = "^[a-z0-9-]+$", message = "Slug must be lowercase letters, numbers, or hyphens")
                @Size(max = 80)
                String slug,
        @Min(1) int displayOrder,
        boolean active,
        @NotBlank @Size(max = 40) String quotePolicy,
        @NotBlank @Size(max = 80) String requiredSkill,
        @NotEmpty @Valid List<LocalisedLabelInput> labels,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
