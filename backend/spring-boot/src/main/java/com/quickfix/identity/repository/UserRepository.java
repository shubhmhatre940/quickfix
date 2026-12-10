package com.quickfix.identity.repository;

import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.shared.security.QuickFixRole;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    Optional<UserEntity> findByPhoneE164(String phoneE164);

    long countByRoleInAndAccountStatus(Collection<QuickFixRole> roles, AccountStatus status);

    List<UserEntity> findByRoleOrderByCreatedAtDesc(QuickFixRole role);
}
