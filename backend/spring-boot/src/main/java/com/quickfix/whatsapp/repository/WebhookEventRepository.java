package com.quickfix.whatsapp.repository;

import com.quickfix.whatsapp.domain.WebhookEventEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEventRepository extends JpaRepository<WebhookEventEntity, UUID> {

    Optional<WebhookEventEntity> findByProviderEventId(String providerEventId);

    boolean existsByProviderEventId(String providerEventId);
}
