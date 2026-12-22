package com.quickfix.whatsapp.application;

import com.quickfix.whatsapp.domain.WhatsAppOutboxMessageEntity;
import com.quickfix.whatsapp.repository.WhatsAppOutboxRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owns short, independent {@code REQUIRES_NEW} transactions for atomic outbox claiming
 * ({@code FOR UPDATE SKIP LOCKED} transitioning {@code PENDING -> PROCESSING}) and post-send
 * finalisation, so external HTTP calls to Meta never hold database row locks and concurrent
 * workers (webhook thread + scheduled poller) can never double-send the same outbox row.
 */
@Service
public class WhatsAppOutboxClaimStore {

    private final WhatsAppOutboxRepository outboxRepository;

    public WhatsAppOutboxClaimStore(WhatsAppOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<WhatsAppOutboxMessageEntity> claimDueMessages(Instant now) {
        List<WhatsAppOutboxMessageEntity> candidates = outboxRepository.lockDuePendingForClaim(now);
        List<WhatsAppOutboxMessageEntity> claimed = new ArrayList<>();
        for (WhatsAppOutboxMessageEntity candidate : candidates) {
            if (candidate.markProcessing(now)) {
                claimed.add(candidate);
            }
        }
        if (!claimed.isEmpty()) {
            outboxRepository.saveAllAndFlush(claimed);
        }
        return claimed;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSent(UUID outboxId, String providerMessageId, Instant now) {
        outboxRepository.findById(outboxId).ifPresent(entity -> {
            entity.markSent(providerMessageId, now);
            outboxRepository.saveAndFlush(entity);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markDeadLetter(UUID outboxId, String reason, Instant now) {
        outboxRepository.findById(outboxId).ifPresent(entity -> {
            entity.markDeadLetter(reason, now);
            outboxRepository.saveAndFlush(entity);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markAmbiguousTimeout(UUID outboxId, String reason, Instant now) {
        outboxRepository.findById(outboxId).ifPresent(entity -> {
            entity.markAmbiguousTimeout(reason, now);
            outboxRepository.saveAndFlush(entity);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public WhatsAppOutboxMessageEntity recordAttemptFailure(
            UUID outboxId, String errorMessage, long baseBackoffSeconds, Instant now) {
        return outboxRepository
                .findById(outboxId)
                .map(entity -> {
                    entity.recordAttemptFailure(errorMessage, baseBackoffSeconds, now);
                    return outboxRepository.saveAndFlush(entity);
                })
                .orElse(null);
    }
}
