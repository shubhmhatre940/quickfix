package com.quickfix.whatsapp.repository;

import com.quickfix.whatsapp.domain.ConversationEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationRepository extends JpaRepository<ConversationEntity, UUID> {

    Optional<ConversationEntity> findByPhoneE164(String phoneE164);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ConversationEntity c WHERE c.phoneE164 = :phoneE164")
    Optional<ConversationEntity> findByPhoneE164ForUpdate(@Param("phoneE164") String phoneE164);
}
