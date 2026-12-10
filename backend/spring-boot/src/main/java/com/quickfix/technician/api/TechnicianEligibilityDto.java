package com.quickfix.technician.api;

import java.util.List;
import java.util.UUID;

public record TechnicianEligibilityDto(
        UUID technicianId,
        TechnicianVerificationStatus verificationStatus,
        boolean activeStatus,
        boolean termsAccepted,
        String acceptedAgreementVersion,
        String requiredAgreementVersion,
        boolean profileComplete,
        boolean canGoOnline,
        List<String> blockingReasons) {}
