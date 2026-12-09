package com.quickfix.identity.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface IdentityAdminSummaryService {

    long countActiveAdmins();

    long countActiveTechnicians();

    Map<UUID, String> findDisplayNamesByIds(Collection<UUID> userIds);

    boolean technicianExists(UUID userId);
}
