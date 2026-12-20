package com.quickfix.whatsapp.repository;

import com.quickfix.whatsapp.domain.OutboxStatus;
import com.quickfix.whatsapp.domain.WhatsAppOutboxMessageEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WhatsAppOutboxRepository extends JpaRepository<WhatsAppOutboxMessageEntity, UUID> {

    List<WhatsAppOutboxMessageEntity> findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(
            OutboxStatus status, Instant now);

    @Query(
            value = "SELECT * FROM whatsapp_outbox_messages "
                    + "WHERE status = 'PENDING' "
                    + "AND provider_message_id IS NULL "
                    + "AND next_retry_at <= :now "
                    + "ORDER BY created_at ASC "
                    + "LIMIT 50 "
                    + "FOR UPDATE SKIP LOCKED",
            nativeQuery = true)
    List<WhatsAppOutboxMessageEntity> lockDuePendingForClaim(@Param("now") Instant now);

    Optional<WhatsAppOutboxMessageEntity> findByProviderMessageId(String providerMessageId);

    Optional<WhatsAppOutboxMessageEntity> findBySourceEventIdAndReplySeq(String sourceEventId, int replySeq);
}
