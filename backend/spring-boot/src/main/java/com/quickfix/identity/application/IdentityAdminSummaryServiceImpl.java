package com.quickfix.identity.application;

import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.security.QuickFixRole;
import java.util.List;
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
}
