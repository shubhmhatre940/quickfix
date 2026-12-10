package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.SupportTicketCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateSupportTicketRequest(
        @NotNull SupportTicketCategory category, @NotBlank @Size(min = 5, max = 2000) String description) {}
