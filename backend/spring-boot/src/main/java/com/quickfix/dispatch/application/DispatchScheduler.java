package com.quickfix.dispatch.application;

import com.quickfix.shared.events.BookingCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Scheduled and event-driven multi-instance safe dispatch worker.
 * Starts dispatch asynchronously right after booking creation commit (within <= 5 seconds)
 * and polls every 2 seconds for operating-hours openings, crash recovery, and wave expiry.
 */
@Component
@ConditionalOnProperty(prefix = "quickfix.scheduling", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DispatchScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(DispatchScheduler.class);

    private final DispatchEngineService dispatchEngineService;

    public DispatchScheduler(DispatchEngineService dispatchEngineService) {
        this.dispatchEngineService = dispatchEngineService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingCreated(BookingCreatedEvent event) {
        try {
            dispatchEngineService.triggerDispatchIfEligible(event.serviceRequestId());
        } catch (RuntimeException ex) {
            LOGGER.warn(
                    "Immediate dispatch trigger deferred to scheduler for request {}: {}",
                    event.serviceRequestId(),
                    ex.getMessage());
        }
    }

    @Scheduled(fixedDelayString = "${quickfix.scheduling.dispatch-poll-ms:2000}")
    public void runDispatchSweep() {
        try {
            DispatchEngineService.WorkerSweepResult result = dispatchEngineService.processDueDispatchWork();
            if (result.dispatchesStarted() > 0 || result.wavesExpired() > 0) {
                LOGGER.info(
                        "Dispatch sweep processed: started={}, expiredWaves={}",
                        result.dispatchesStarted(),
                        result.wavesExpired());
            }
        } catch (RuntimeException ex) {
            LOGGER.warn("Dispatch worker tick encountered error: {}", ex.getMessage());
        }
    }
}
