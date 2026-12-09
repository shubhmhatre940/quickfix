package com.quickfix.catalogue.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateIssueTypeRequest(
        @Min(1) int displayOrder,
        boolean active,
        @NotEmpty @Valid List<LocalisedLabelInput> labels,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
