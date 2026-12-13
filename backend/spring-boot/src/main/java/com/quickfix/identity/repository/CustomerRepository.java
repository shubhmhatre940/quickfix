package com.quickfix.identity.repository;

import com.quickfix.identity.domain.CustomerEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<CustomerEntity, UUID> {

    Optional<CustomerEntity> findByPhoneE164(String phoneE164);
}
