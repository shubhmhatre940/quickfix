package com.quickfix.technician.api;

import java.util.UUID;

public record TechnicianTrackingSummaryDto(
        UUID technicianId, String firstName, String displayName, String phoneE164, String preferredLanguage) {}
