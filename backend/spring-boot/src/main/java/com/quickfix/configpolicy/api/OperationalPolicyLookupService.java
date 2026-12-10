package com.quickfix.configpolicy.api;

import java.time.Instant;
import java.util.UUID;

public interface OperationalPolicyLookupService {

    DispatchPolicyView resolveDispatchPolicy(Instant atTime);

    WarrantyPolicyView resolveWarrantyPolicy(UUID serviceId, Instant atTime);

    WeeklyRemittancePolicyView resolveWeeklyRemittancePolicy(Instant atTime);

    TrackingPresencePolicyView resolveTrackingPresencePolicy(Instant atTime);
}
