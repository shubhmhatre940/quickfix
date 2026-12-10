package com.quickfix.presence.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PresenceMaintenanceScheduler {

    private final PresenceService presenceService;

    public PresenceMaintenanceScheduler(PresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @Scheduled(fixedDelayString = "${quickfix.scheduling.stale-check-ms:10000}")
    public void sweepStaleAndExpiredSessions() {
        presenceService.runMaintenanceSweep();
    }
}
