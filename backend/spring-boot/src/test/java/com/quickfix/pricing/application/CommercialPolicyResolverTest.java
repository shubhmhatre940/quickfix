package com.quickfix.pricing.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.catalogue.api.ServiceRefDto;
import com.quickfix.pricing.api.CancellationActorType;
import com.quickfix.pricing.api.CommissionScopeType;
import com.quickfix.pricing.api.PolicyApprovalStatus;
import com.quickfix.pricing.api.ResolvedCancellationDto;
import com.quickfix.pricing.api.ResolvedCommercialSnapshot;
import com.quickfix.pricing.api.ResolvedCommissionDto;
import com.quickfix.pricing.api.ResolvedVisitFeeDto;
import com.quickfix.pricing.domain.CancellationPolicyEntity;
import com.quickfix.pricing.domain.CommissionRuleEntity;
import com.quickfix.pricing.domain.ServiceFeeConfigEntity;
import com.quickfix.pricing.repository.CancellationPolicyRepository;
import com.quickfix.pricing.repository.CommissionRuleRepository;
import com.quickfix.pricing.repository.ServiceFeeConfigRepository;
import com.quickfix.shared.error.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CommercialPolicyResolverTest {

    private static final UUID CATEGORY_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID SERVICE_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID AREA_ID = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID TECH_ID = UUID.fromString("99999999-0000-4000-8000-000000000001");

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T1 = Instant.parse("2026-06-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-07-01T00:00:00Z");

    private CatalogueLookupService catalogueLookupService;
    private CommissionRuleRepository commissionRuleRepository;
    private ServiceFeeConfigRepository feeConfigRepository;
    private CancellationPolicyRepository cancellationPolicyRepository;
    private CommercialPolicyResolverImpl resolver;

    @BeforeEach
    void setUp() {
        catalogueLookupService = mock(CatalogueLookupService.class);
        commissionRuleRepository = mock(CommissionRuleRepository.class);
        feeConfigRepository = mock(ServiceFeeConfigRepository.class);
        cancellationPolicyRepository = mock(CancellationPolicyRepository.class);
        resolver = new CommercialPolicyResolverImpl(
                catalogueLookupService, commissionRuleRepository, feeConfigRepository, cancellationPolicyRepository);
    }

    @Test
    void enforcesFiveLevelCommissionPrecedenceOrder() {
        CommissionRuleEntity global =
                commissionRule(CommissionScopeType.GLOBAL, null, null, null, 1, 1200, null, false, T0, null);
        CommissionRuleEntity category =
                commissionRule(CommissionScopeType.CATEGORY, CATEGORY_ID, null, null, 1, 1300, null, false, T0, null);
        CommissionRuleEntity service =
                commissionRule(CommissionScopeType.SERVICE, null, SERVICE_ID, null, 1, 1400, 1100, true, T0, null);
        CommissionRuleEntity tech =
                commissionRule(CommissionScopeType.TECHNICIAN, null, null, TECH_ID, 1, 1000, null, false, T0, null);
        CommissionRuleEntity techService = commissionRule(
                CommissionScopeType.TECHNICIAN_SERVICE, null, SERVICE_ID, TECH_ID, 1, 900, 800, false, T0, null);

        // 1. Global only
        when(commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(global));
        ResolvedCommissionDto rGlobal = resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, TECH_ID, false, T1);
        assertThat(rGlobal.scopeType()).isEqualTo(CommissionScopeType.GLOBAL);
        assertThat(rGlobal.effectiveRateBps()).isEqualTo(1200);

        // 2. Category beats Global
        when(commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(global, category));
        ResolvedCommissionDto rCat = resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, TECH_ID, false, T1);
        assertThat(rCat.scopeType()).isEqualTo(CommissionScopeType.CATEGORY);
        assertThat(rCat.effectiveRateBps()).isEqualTo(1300);

        // 3. Service beats Category + applies repeatRateBps and includeVisitFeeInBase
        when(commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(global, category, service));
        ResolvedCommissionDto rServiceStd = resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, TECH_ID, false, T1);
        assertThat(rServiceStd.scopeType()).isEqualTo(CommissionScopeType.SERVICE);
        assertThat(rServiceStd.effectiveRateBps()).isEqualTo(1400);
        assertThat(rServiceStd.repeatRateApplied()).isFalse();
        assertThat(rServiceStd.includeVisitFeeInBase()).isTrue();

        ResolvedCommissionDto rServiceRepeat = resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, TECH_ID, true, T1);
        assertThat(rServiceRepeat.effectiveRateBps()).isEqualTo(1100);
        assertThat(rServiceRepeat.repeatRateApplied()).isTrue();

        // 4. Technician beats Service (repeatRate null -> falls back to standard rate)
        when(commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(global, category, service, tech));
        ResolvedCommissionDto rTech = resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, TECH_ID, true, T1);
        assertThat(rTech.scopeType()).isEqualTo(CommissionScopeType.TECHNICIAN);
        assertThat(rTech.effectiveRateBps()).isEqualTo(1000);
        assertThat(rTech.repeatRateApplied()).isFalse();

        // 5. Technician + Service beats all
        when(commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(global, category, service, tech, techService));
        ResolvedCommissionDto rTechSvc = resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, TECH_ID, true, T1);
        assertThat(rTechSvc.scopeType()).isEqualTo(CommissionScopeType.TECHNICIAN_SERVICE);
        assertThat(rTechSvc.effectiveRateBps()).isEqualTo(800);
        assertThat(rTechSvc.repeatRateApplied()).isTrue();
    }

    @Test
    void respectsEffectiveDateHalfOpenBoundariesAndVersionTieBreakers() {
        CommissionRuleEntity v1 =
                commissionRule(CommissionScopeType.GLOBAL, null, null, null, 1, 1200, null, false, T0, T2);
        CommissionRuleEntity v2Future =
                commissionRule(CommissionScopeType.GLOBAL, null, null, null, 2, 1500, null, false, T2, null);
        CommissionRuleEntity v3SameStart =
                commissionRule(CommissionScopeType.GLOBAL, null, null, null, 3, 1600, null, false, T2, null);

        when(commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(v1, v2Future, v3SameStart));

        // Before T0 -> no effective rule
        assertThatThrownBy(() -> resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, null, false, T0.minusSeconds(1)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("No approved effective commission rule");

        // Exactly at T0 -> v1 active
        assertThat(resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, null, false, T0)
                        .effectiveRateBps())
                .isEqualTo(1200);

        // 1 second before T2 -> v1 still active
        assertThat(resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, null, false, T2.minusSeconds(1))
                        .effectiveRateBps())
                .isEqualTo(1200);

        // Exactly at T2 -> v1 expired (effectiveTo == T2), v3 wins over v2 due to higher version
        ResolvedCommissionDto atT2 = resolver.resolveCommission(SERVICE_ID, CATEGORY_ID, null, false, T2);
        assertThat(atT2.version()).isEqualTo(3);
        assertThat(atT2.effectiveRateBps()).isEqualTo(1600);
    }

    @Test
    void resolvesVisitFeeAreaOverrideAndFallbackAndAllFourCancellationPolicies() {
        when(catalogueLookupService.findServiceById(SERVICE_ID))
                .thenReturn(Optional.of(
                        new ServiceRefDto(SERVICE_ID, CATEGORY_ID, "elec-fan", "electrician", true, "ELECTRICIAN")));
        when(commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(
                        commissionRule(CommissionScopeType.GLOBAL, null, null, null, 1, 1200, null, false, T0, null)));

        ServiceFeeConfigEntity defaultFee = visitFee(SERVICE_ID, null, 1, 19900L, T0, null);
        ServiceFeeConfigEntity areaFee = visitFee(SERVICE_ID, AREA_ID, 1, 24900L, T2, null);
        when(feeConfigRepository.findByServiceIdAndApprovalStatus(SERVICE_ID, PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(defaultFee, areaFee));

        CancellationPolicyEntity cCust =
                cancellation(CancellationActorType.CUSTOMER_CANCELLATION, null, null, 1, false, 15, T0, null);
        CancellationPolicyEntity cCustServiceOverride =
                cancellation(CancellationActorType.CUSTOMER_CANCELLATION, SERVICE_ID, null, 1, true, 10, T0, null);
        CancellationPolicyEntity cCustNoShow =
                cancellation(CancellationActorType.CUSTOMER_NO_SHOW, null, null, 1, false, 15, T0, null);
        CancellationPolicyEntity cTechCancel =
                cancellation(CancellationActorType.TECHNICIAN_CANCELLATION, null, null, 1, false, 15, T0, null);
        CancellationPolicyEntity cTechNoShow =
                cancellation(CancellationActorType.TECHNICIAN_NO_SHOW, null, null, 1, false, 15, T0, null);
        when(cancellationPolicyRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED))
                .thenReturn(List.of(cCust, cCustServiceOverride, cCustNoShow, cTechCancel, cTechNoShow));

        // At T1 (before areaFee effectiveFrom T2) -> falls back to default 19900 paise
        ResolvedCommercialSnapshot snapT1 = resolver.resolve(SERVICE_ID, AREA_ID, TECH_ID, false, T1);
        assertThat(snapT1.visitFee().visitingFeePaise()).isEqualTo(19900L);
        assertThat(snapT1.visitFee().areaId()).isNull();
        assertThat(snapT1.cancellationPolicies()).hasSize(4);
        assertThat(snapT1.cancellationPolicies()
                        .get(CancellationActorType.CUSTOMER_CANCELLATION)
                        .feeEnabled())
                .isTrue();
        assertThat(snapT1.cancellationPolicies()
                        .get(CancellationActorType.CUSTOMER_NO_SHOW)
                        .noShowWaitMinutes())
                .isEqualTo(15);

        // At T2 -> area override activates (24900 paise)
        ResolvedVisitFeeDto feeT2 = resolver.resolveVisitFee(SERVICE_ID, AREA_ID, T2);
        assertThat(feeT2.visitingFeePaise()).isEqualTo(24900L);
        assertThat(feeT2.areaId()).isEqualTo(AREA_ID);

        Map<CancellationActorType, ResolvedCancellationDto> cancelMap =
                resolver.resolveCancellationPolicies(UUID.randomUUID(), null, T2);
        assertThat(cancelMap.get(CancellationActorType.CUSTOMER_CANCELLATION).feeEnabled())
                .isFalse();
    }

    private CommissionRuleEntity commissionRule(
            CommissionScopeType scope,
            UUID categoryId,
            UUID serviceId,
            UUID techId,
            int version,
            int rateBps,
            Integer repeatRateBps,
            boolean includeVisitFee,
            Instant from,
            Instant to) {
        return new CommissionRuleEntity(
                UUID.randomUUID(),
                scope,
                categoryId,
                serviceId,
                techId,
                version,
                rateBps,
                500,
                2500,
                repeatRateBps,
                includeVisitFee,
                false,
                from,
                to,
                PolicyApprovalStatus.APPROVED,
                false,
                null,
                from,
                "unit test rule",
                null,
                from);
    }

    private ServiceFeeConfigEntity visitFee(
            UUID serviceId, UUID areaId, int version, long feePaise, Instant from, Instant to) {
        return new ServiceFeeConfigEntity(
                UUID.randomUUID(),
                serviceId,
                areaId,
                version,
                feePaise,
                true,
                false,
                true,
                true,
                "PLACEHOLDER",
                from,
                to,
                PolicyApprovalStatus.APPROVED,
                false,
                null,
                from,
                "unit test fee",
                null,
                from);
    }

    private CancellationPolicyEntity cancellation(
            CancellationActorType actorType,
            UUID serviceId,
            UUID areaId,
            int version,
            boolean feeEnabled,
            int waitMinutes,
            Instant from,
            Instant to) {
        return new CancellationPolicyEntity(
                UUID.randomUUID(),
                actorType,
                serviceId,
                areaId,
                version,
                feeEnabled,
                0,
                waitMinutes,
                0L,
                5000,
                "RECORDED_MANUAL",
                3,
                7,
                "Test cancellation notice",
                from,
                to,
                PolicyApprovalStatus.APPROVED,
                false,
                null,
                from,
                "unit test cancellation",
                null,
                from);
    }
}
