package com.quickfix.catalogue.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateServiceAreaRequest(
        @NotBlank
                @Pattern(regexp = "^[a-z0-9-]+$", message = "Code must be lowercase letters, numbers, or hyphens")
                @Size(max = 60)
                String code,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 120) String locality,
        @NotBlank @Size(max = 80) String city,
        @NotBlank @Size(max = 80) String state,
        @NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "Indian pincode must be 6 digits") String pincode,
        @NotBlank @Size(max = 64) String timezone,
        Double centroidLat,
        Double centroidLng,
        boolean active,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
