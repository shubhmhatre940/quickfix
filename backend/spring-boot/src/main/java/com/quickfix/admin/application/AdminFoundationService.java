package com.quickfix.admin.application;

import com.quickfix.admin.web.dto.AdminOverviewResponse;
import com.quickfix.audit.api.AuditService;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminFoundationService {

    private final IdentityAdminSummaryService identityAdminSummaryService;
    private final AuditService auditService;
    private final Clock clock;

    public AdminFoundationService(
            IdentityAdminSummaryService identityAdminSummaryService, AuditService auditService, Clock clock) {
        this.identityAdminSummaryService = identityAdminSummaryService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse getOverview(AuthenticatedPrincipal principal) {
        return new AdminOverviewResponse(
                "PHASE_1_FOUNDATION",
                principal.role().name(),
                identityAdminSummaryService.countActiveAdmins(),
                identityAdminSummaryService.countActiveTechnicians(),
                auditService.findRecent(20).size(),
                Instant.now(clock));
    }
}
