package com.quickfix.whatsapp.repository;

import com.quickfix.whatsapp.domain.ConversationEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationRepository extends JpaRepository<ConversationEntity, UUID> {

    Optional<ConversationEntity> findByPhoneE164(String phoneE164);
}
