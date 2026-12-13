package com.quickfix.whatsapp.repository;

import com.quickfix.whatsapp.domain.OutboxStatus;
import com.quickfix.whatsapp.domain.WhatsAppOutboxMessageEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WhatsAppOutboxRepository extends JpaRepository<WhatsAppOutboxMessageEntity, UUID> {

    List<WhatsAppOutboxMessageEntity> findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(
            OutboxStatus status, Instant now);

    Optional<WhatsAppOutboxMessageEntity> findByProviderMessageId(String providerMessageId);
}
