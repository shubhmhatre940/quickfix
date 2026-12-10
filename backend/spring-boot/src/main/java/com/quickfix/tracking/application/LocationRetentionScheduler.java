package com.quickfix.tracking.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LocationRetentionScheduler {

    private final LocationIngestionService locationIngestionService;

    public LocationRetentionScheduler(LocationIngestionService locationIngestionService) {
        this.locationIngestionService = locationIngestionService;
    }

    @Scheduled(fixedDelayString = "${quickfix.scheduling.retention-check-ms:3600000}")
    public void purgeExpiredLocations() {
        locationIngestionService.purgeExpiredRawSnapshots();
    }
}
