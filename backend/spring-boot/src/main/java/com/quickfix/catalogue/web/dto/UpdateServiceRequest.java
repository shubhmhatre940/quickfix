package com.quickfix.catalogue.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UpdateServiceRequest(
        @NotNull UUID categoryId,
        @Min(1) int displayOrder,
        boolean active,
        @NotBlank @Size(max = 40) String quotePolicy,
        @NotBlank @Size(max = 80) String requiredSkill,
        @NotEmpty @Valid List<LocalisedLabelInput> labels,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
