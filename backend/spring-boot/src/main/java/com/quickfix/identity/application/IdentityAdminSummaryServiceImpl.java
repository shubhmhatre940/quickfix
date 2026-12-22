package com.quickfix.identity.application;

import com.quickfix.identity.api.CustomerContactDto;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.identity.api.TechnicianIdentityDto;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.CustomerEntity;
import com.quickfix.identity.domain.TechnicianCredentialEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.CustomerRepository;
import com.quickfix.identity.repository.TechnicianCredentialRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.QuickFixRole;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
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
    private final CustomerRepository customerRepository;
    private final TechnicianCredentialRepository credentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public IdentityAdminSummaryServiceImpl(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            TechnicianCredentialRepository credentialRepository,
            PasswordEncoder passwordEncoder,
            Clock clock) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.credentialRepository = credentialRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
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

    @Override
    @Transactional(readOnly = true)
    public Optional<TechnicianIdentityDto> findTechnicianIdentity(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return userRepository
                .findById(userId)
                .filter(user -> user.getRole() == QuickFixRole.TECHNICIAN)
                .map(this::toTechIdentity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TechnicianIdentityDto> listTechnicianIdentities() {
        return userRepository.findByRoleOrderByCreatedAtDesc(QuickFixRole.TECHNICIAN).stream()
                .map(this::toTechIdentity)
                .toList();
    }

    @Override
    @Transactional
    public TechnicianIdentityDto createTechnicianAccount(String phoneE164, String displayName, String rawPassword) {
        String normalizedPhone = phoneE164.trim();
        if (userRepository.findByPhoneE164(normalizedPhone).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "PHONE_ALREADY_REGISTERED",
                    "A user with this phone number is already registered");
        }
        Instant now = Instant.now(clock);
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity(
                userId,
                normalizedPhone,
                null,
                displayName.trim(),
                QuickFixRole.TECHNICIAN,
                AccountStatus.ACTIVE,
                null,
                null,
                false,
                now);
        userRepository.save(user);
        credentialRepository.save(
                new TechnicianCredentialEntity(UUID.randomUUID(), userId, passwordEncoder.encode(rawPassword), now));
        return toTechIdentity(user);
    }

    @Override
    @Transactional
    public void updateTechnicianDisplayName(UUID userId, String displayName) {
        UserEntity user = userRepository
                .findById(userId)
                .filter(u -> u.getRole() == QuickFixRole.TECHNICIAN)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "TECHNICIAN_NOT_FOUND", "Technician not found"));
        user.updateProfileDisplayName(displayName.trim(), Instant.now(clock));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void updateTechnicianAccountStatus(UUID userId, String accountStatus) {
        UserEntity user = userRepository
                .findById(userId)
                .filter(u -> u.getRole() == QuickFixRole.TECHNICIAN)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "TECHNICIAN_NOT_FOUND", "Technician not found"));
        AccountStatus targetStatus;
        try {
            targetStatus = AccountStatus.valueOf(accountStatus);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Invalid account status");
        }
        user.updateAccountStatus(targetStatus, Instant.now(clock));
        userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerContactDto> findCustomerContact(UUID customerId) {
        if (customerId == null) {
            return Optional.empty();
        }
        return customerRepository.findById(customerId).map(this::toCustomerContact);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, CustomerContactDto> findCustomerContactsByIds(Collection<UUID> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<UUID> nonNullIds = customerIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (nonNullIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, CustomerContactDto> map = new HashMap<>();
        for (CustomerEntity c : customerRepository.findAllById(nonNullIds)) {
            map.put(c.getId(), toCustomerContact(c));
        }
        return map;
    }

    private CustomerContactDto toCustomerContact(CustomerEntity customer) {
        return new CustomerContactDto(
                customer.getId(), customer.getDisplayName(), customer.getPhoneE164(), customer.getPreferredLanguage());
    }

    private TechnicianIdentityDto toTechIdentity(UserEntity user) {
        return new TechnicianIdentityDto(
                user.getId(),
                user.getPhoneE164(),
                user.getDisplayName(),
                user.getAccountStatus().name(),
                user.getLastLoginAt(),
                user.getCreatedAt());
    }
}
