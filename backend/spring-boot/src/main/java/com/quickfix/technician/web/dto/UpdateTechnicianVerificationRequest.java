package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.TechnicianVerificationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTechnicianVerificationRequest(
        @NotNull TechnicianVerificationStatus verificationStatus,
        boolean activeStatus,
        @NotBlank @Size(min = 3, max = 500) String reason) {}
