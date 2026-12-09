package com.quickfix.pricing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickfix.audit.api.AuditService;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.pricing.api.CommissionScopeType;
import com.quickfix.pricing.api.PolicyApprovalStatus;
import com.quickfix.pricing.domain.CommissionRuleEntity;
import com.quickfix.pricing.repository.CancellationPolicyRepository;
import com.quickfix.pricing.repository.CommissionRuleRepository;
import com.quickfix.pricing.repository.ServiceFeeConfigRepository;
import com.quickfix.pricing.web.dto.ApprovePolicyRequest;
import com.quickfix.pricing.web.dto.CommissionRuleResponse;
import com.quickfix.pricing.web.dto.CreateCommissionRuleRequest;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthChannel;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.security.QuickFixRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PricingConfigServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");

    private ServiceFeeConfigRepository feeRepo;
    private CommissionRuleRepository commissionRepo;
    private CancellationPolicyRepository cancellationRepo;
    private CatalogueLookupService catalogueLookup;
    private IdentityAdminSummaryService identitySummary;
    private AuditService auditService;
    private PricingConfigService service;

    @BeforeEach
    void setUp() {
        feeRepo = mock(ServiceFeeConfigRepository.class);
        commissionRepo = mock(CommissionRuleRepository.class);
        cancellationRepo = mock(CancellationPolicyRepository.class);
        catalogueLookup = mock(CatalogueLookupService.class);
        identitySummary = mock(IdentityAdminSummaryService.class);
        auditService = mock(AuditService.class);
        service = new PricingConfigService(
                feeRepo,
                commissionRepo,
                cancellationRepo,
                catalogueLookup,
                identitySummary,
                auditService,
                Clock.fixed(NOW, ZoneOffset.UTC));

        CommissionRuleEntity activeGlobal = new CommissionRuleEntity(
                UUID.randomUUID(),
                CommissionScopeType.GLOBAL,
                null,
                null,
                null,
                1,
                1200,
                500,
                2500,
                null,
                false,
                false,
                Instant.parse("2026-01-01T00:00:00Z"),
                null,
                PolicyApprovalStatus.APPROVED,
                false,
                null,
                Instant.parse("2026-01-01T00:00:00Z"),
                "Seed default",
                null,
                Instant.parse("2026-01-01T00:00:00Z"));
        when(commissionRepo.findByScopeTypeAndApprovalStatusOrderByEffectiveFromDescVersionDesc(
                        CommissionScopeType.GLOBAL, PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(activeGlobal));
    }

    @Test
    void rejectsCommissionRatesOutsideConfiguredAllowedRange() {
        AuthenticatedPrincipal admin = principal("Admin One");
        UUID categoryId = UUID.randomUUID();
        when(catalogueLookup.categoryExists(categoryId)).thenReturn(true);

        CreateCommissionRuleRequest tooLow = new CreateCommissionRuleRequest(
                CommissionScopeType.CATEGORY,
                categoryId,
                null,
                null,
                499,
                null,
                null,
                null,
                false,
                false,
                NOW,
                null,
                false,
                "Attempt below 5%");

        assertThatThrownBy(() -> service.createCommissionRule(tooLow, admin, "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(api.getCode()).isEqualTo("COMMISSION_RATE_OUT_OF_BOUNDS");
                    assertThat(api.getMessage()).contains("500").contains("2500");
                });

        CreateCommissionRuleRequest tooHighRepeat = new CreateCommissionRuleRequest(
                CommissionScopeType.CATEGORY,
                categoryId,
                null,
                null,
                1200,
                null,
                null,
                2501,
                false,
                false,
                NOW,
                null,
                false,
                "Attempt repeat above 25%");

        assertThatThrownBy(() -> service.createCommissionRule(tooHighRepeat, admin, "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("COMMISSION_RATE_OUT_OF_BOUNDS"));
    }

    @Test
    void enforcesDistinctSecondApproverForHighImpactChanges() {
        AuthenticatedPrincipal creator = principal("Creator Admin");
        AuthenticatedPrincipal approver = principal("Approver Admin");
        UUID ruleId = UUID.randomUUID();

        CommissionRuleEntity pending = new CommissionRuleEntity(
                ruleId,
                CommissionScopeType.GLOBAL,
                null,
                null,
                null,
                2,
                1500,
                500,
                2500,
                null,
                false,
                false,
                NOW,
                null,
                PolicyApprovalStatus.PENDING_SECOND_APPROVAL,
                true,
                null,
                null,
                "Pending increase",
                creator.userId(),
                NOW);
        when(commissionRepo.findById(ruleId)).thenReturn(Optional.of(pending));
        when(identitySummary.findDisplayNamesByIds(any()))
                .thenReturn(Map.of(creator.userId(), creator.displayName(), approver.userId(), approver.displayName()));

        assertThatThrownBy(() -> service.approveCommissionRule(
                        ruleId, new ApprovePolicyRequest("Self approve"), creator, "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("SECOND_APPROVER_MUST_DIFFER"));

        CommissionRuleResponse approved = service.approveCommissionRule(
                ruleId, new ApprovePolicyRequest("Verified by second Super Admin"), approver, "127.0.0.1");
        assertThat(approved.approvalStatus()).isEqualTo(PolicyApprovalStatus.APPROVED);
        assertThat(approved.approvedByName()).isEqualTo("Approver Admin");
        verify(auditService).record(any());
    }

    private AuthenticatedPrincipal principal(String name) {
        return new AuthenticatedPrincipal(
                UUID.randomUUID(), name, QuickFixRole.SUPER_ADMIN, AuthChannel.ADMIN, UUID.randomUUID());
    }
}
