package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.SupportTicketCategory;
import java.time.Instant;
import java.util.UUID;

public record SupportTicketResponse(
        UUID id, SupportTicketCategory category, String description, String status, Instant createdAt) {}
