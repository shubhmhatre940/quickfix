package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.TechnicianVerificationStatus;
import java.time.Instant;
import java.util.UUID;

public record AdminTechnicianSummaryResponse(
        UUID userId,
        String phoneE164,
        String displayName,
        String accountStatus,
        TechnicianVerificationStatus verificationStatus,
        boolean activeStatus,
        int experienceYears,
        String agreementVersion,
        boolean termsAcceptedForCurrentVersion,
        int skillCount,
        int verifiedSkillCount,
        int areaCount,
        int documentCount,
        int pendingDocumentCount,
        String verifiedByName,
        Instant verifiedAt,
        Instant createdAt) {}
