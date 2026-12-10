package com.quickfix.technician.web.dto;

import com.quickfix.technician.api.TechnicianEligibilityDto;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TechnicianProfileResponse(
        UUID userId,
        String phoneE164,
        String displayName,
        String accountStatus,
        TechnicianVerificationStatus verificationStatus,
        boolean activeStatus,
        int experienceYears,
        String bio,
        String preferredLanguage,
        String spokenLanguages,
        String emergencyContactName,
        String emergencyContactPhone,
        String agreementVersion,
        Instant agreementAcceptedAt,
        String requiredAgreementVersion,
        boolean agreementIsPlaceholder,
        String verificationReason,
        String verifiedByName,
        Instant verifiedAt,
        int profileCompletionPercent,
        TechnicianEligibilityDto eligibility,
        List<TechnicianSkillResponse> skills,
        List<TechnicianAreaResponse> serviceAreas,
        List<TechnicianDocumentResponse> documents,
        List<TermsAcceptanceResponse> termsHistory,
        Instant createdAt,
        Instant updatedAt) {}
