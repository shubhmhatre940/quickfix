package com.quickfix.identity.application;

import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.security.QuickFixRole;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityAdminSummaryServiceImpl implements IdentityAdminSummaryService {

    private static final List<QuickFixRole> ADMIN_ROLES = List.of(
            QuickFixRole.SUPER_ADMIN,
            QuickFixRole.OPERATIONS_ADMIN,
            QuickFixRole.FINANCE_ADMIN,
            QuickFixRole.SUPPORT_AGENT,
            QuickFixRole.READ_ONLY_ANALYST);

    private final UserRepository userRepository;

    public IdentityAdminSummaryServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveAdmins() {
        return userRepository.countByRoleInAndAccountStatus(ADMIN_ROLES, AccountStatus.ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveTechnicians() {
        return userRepository.countByRoleInAndAccountStatus(List.of(QuickFixRole.TECHNICIAN), AccountStatus.ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> findDisplayNamesByIds(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<UUID> nonNullIds = userIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (nonNullIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, String> names = new HashMap<>();
        for (UserEntity user : userRepository.findAllById(nonNullIds)) {
            names.put(user.getId(), user.getDisplayName());
        }
        return names;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean technicianExists(UUID userId) {
        if (userId == null) {
            return false;
        }
        return userRepository
                .findById(userId)
                .map(user -> user.getRole() == QuickFixRole.TECHNICIAN)
                .orElse(false);
    }
}
