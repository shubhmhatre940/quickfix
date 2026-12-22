package com.quickfix.identity.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface IdentityAdminSummaryService {

    long countActiveAdmins();

    long countActiveTechnicians();

    Map<UUID, String> findDisplayNamesByIds(Collection<UUID> userIds);

    boolean technicianExists(UUID userId);

    Optional<TechnicianIdentityDto> findTechnicianIdentity(UUID userId);

    List<TechnicianIdentityDto> listTechnicianIdentities();

    TechnicianIdentityDto createTechnicianAccount(String phoneE164, String displayName, String rawPassword);

    void updateTechnicianDisplayName(UUID userId, String displayName);

    void updateTechnicianAccountStatus(UUID userId, String accountStatus);

    Optional<CustomerContactDto> findCustomerContact(UUID customerId);

    Map<UUID, CustomerContactDto> findCustomerContactsByIds(Collection<UUID> customerIds);
}
