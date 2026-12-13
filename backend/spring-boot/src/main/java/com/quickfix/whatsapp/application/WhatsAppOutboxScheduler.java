package com.quickfix.whatsapp.application;

import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WhatsAppOutboxScheduler {

    private final WhatsAppOutboxService outboxService;

    public WhatsAppOutboxScheduler(WhatsAppOutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @Scheduled(fixedDelayString = "${quickfix.whatsapp.outbox-poll-ms:5000}")
    public void pollOutbox() {
        outboxService.dispatchDueMessages(Instant.now());
    }
}
