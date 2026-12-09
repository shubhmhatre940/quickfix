package com.quickfix.catalogue.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateCategoryRequest(
        @NotBlank
                @Pattern(regexp = "^[a-z0-9-]+$", message = "Slug must be lowercase letters, numbers, or hyphens")
                @Size(max = 80)
                String slug,
        @Min(1) int displayOrder,
        boolean active,
        @Size(max = 80) String iconKey,
        @NotEmpty @Valid List<LocalisedLabelInput> labels,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
