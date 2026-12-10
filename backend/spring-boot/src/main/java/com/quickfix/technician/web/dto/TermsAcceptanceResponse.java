package com.quickfix.technician.web.dto;

import java.time.Instant;
import java.util.UUID;

public record TermsAcceptanceResponse(
        UUID id, String agreementVersion, boolean placeholderAgreement, Instant acceptedAt) {}
