package com.quickfix.shared.events;

import java.util.UUID;

public record TechnicianStatusChangedEvent(UUID technicianId, String verificationStatus, boolean activeStatus) {}
