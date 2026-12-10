package com.quickfix.technician.api;

import java.util.UUID;

public interface TechnicianEligibilityService {

    TechnicianEligibilityDto getEligibility(UUID technicianId);
}
