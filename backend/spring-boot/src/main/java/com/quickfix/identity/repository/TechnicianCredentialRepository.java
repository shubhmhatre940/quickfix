package com.quickfix.identity.repository;

import com.quickfix.identity.domain.TechnicianCredentialEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianCredentialRepository extends JpaRepository<TechnicianCredentialEntity, UUID> {

    Optional<TechnicianCredentialEntity> findByUserId(UUID userId);
}
