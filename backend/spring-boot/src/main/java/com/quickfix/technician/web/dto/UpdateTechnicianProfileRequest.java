package com.quickfix.technician.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateTechnicianProfileRequest(
        @NotBlank @Size(min = 2, max = 120) String displayName,
        @Min(0) @Max(60) int experienceYears,
        @Size(max = 1000) String bio,
        @NotBlank @Pattern(regexp = "^(en|hi|mr)$", message = "Preferred language must be en, hi, or mr")
                String preferredLanguage,
        @NotBlank @Size(max = 60) String spokenLanguages,
        @Size(max = 120) String emergencyContactName,
        @Pattern(regexp = "^$|^\\+[1-9]\\d{7,14}$", message = "Emergency phone must be valid E.164 format")
                String emergencyContactPhone,
        @Valid List<TechnicianSkillInput> skills,
        @Valid List<TechnicianAreaInput> serviceAreas) {}
