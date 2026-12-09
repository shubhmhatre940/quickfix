package com.quickfix.pricing.application;

import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.catalogue.api.ServiceRefDto;
import com.quickfix.pricing.api.CancellationActorType;
import com.quickfix.pricing.api.CommercialPolicyResolver;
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
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommercialPolicyResolverImpl implements CommercialPolicyResolver {

    private static final Comparator<CommissionRuleEntity> COMMISSION_ORDER = Comparator.comparing(
                    CommissionRuleEntity::getEffectiveFrom)
            .thenComparingInt(CommissionRuleEntity::getVersion)
            .thenComparing(CommissionRuleEntity::getCreatedAt);

    private static final Comparator<ServiceFeeConfigEntity> VISIT_FEE_ORDER = Comparator.comparing(
                    ServiceFeeConfigEntity::getEffectiveFrom)
            .thenComparingInt(ServiceFeeConfigEntity::getVersion)
            .thenComparing(ServiceFeeConfigEntity::getCreatedAt);

    private static final Comparator<CancellationPolicyEntity> CANCELLATION_ORDER = Comparator.comparing(
                    CancellationPolicyEntity::getEffectiveFrom)
            .thenComparingInt(CancellationPolicyEntity::getVersion)
            .thenComparing(CancellationPolicyEntity::getCreatedAt);

    private final CatalogueLookupService catalogueLookupService;
    private final CommissionRuleRepository commissionRuleRepository;
    private final ServiceFeeConfigRepository feeConfigRepository;
    private final CancellationPolicyRepository cancellationPolicyRepository;

    public CommercialPolicyResolverImpl(
            CatalogueLookupService catalogueLookupService,
            CommissionRuleRepository commissionRuleRepository,
            ServiceFeeConfigRepository feeConfigRepository,
            CancellationPolicyRepository cancellationPolicyRepository) {
        this.catalogueLookupService = catalogueLookupService;
        this.commissionRuleRepository = commissionRuleRepository;
        this.feeConfigRepository = feeConfigRepository;
        this.cancellationPolicyRepository = cancellationPolicyRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ResolvedCommercialSnapshot resolve(
            UUID serviceId, UUID areaId, UUID technicianId, boolean repeatBooking, Instant atTime) {
        if (serviceId == null || atTime == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_FAILED",
                    "serviceId and atTime are required to resolve policies");
        }
        ServiceRefDto service = catalogueLookupService
                .findServiceById(serviceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found"));

        ResolvedCommissionDto commission =
                resolveCommission(service.serviceId(), service.categoryId(), technicianId, repeatBooking, atTime);
        ResolvedVisitFeeDto visitFee = resolveVisitFee(service.serviceId(), areaId, atTime);
        Map<CancellationActorType, ResolvedCancellationDto> cancellations =
                resolveCancellationPolicies(service.serviceId(), areaId, atTime);

        return new ResolvedCommercialSnapshot(
                service.serviceId(),
                service.categoryId(),
                areaId,
                technicianId,
                repeatBooking,
                atTime,
                commission,
                visitFee,
                cancellations);
    }

    @Override
    @Transactional(readOnly = true)
    public ResolvedCommissionDto resolveCommission(
            UUID serviceId, UUID categoryId, UUID technicianId, boolean repeatBooking, Instant atTime) {
        List<CommissionRuleEntity> effectiveRules =
                commissionRuleRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED).stream()
                        .filter(rule -> isEffectiveAt(rule.getEffectiveFrom(), rule.getEffectiveTo(), atTime))
                        .toList();

        Optional<CommissionRuleEntity> winner = Optional.empty();
        if (technicianId != null && serviceId != null) {
            winner = pickLatestCommission(
                    effectiveRules,
                    r -> r.getScopeType() == CommissionScopeType.TECHNICIAN_SERVICE
                            && technicianId.equals(r.getScopeTechnicianId())
                            && serviceId.equals(r.getScopeServiceId()));
        }
        if (winner.isEmpty() && technicianId != null) {
            winner = pickLatestCommission(
                    effectiveRules,
                    r -> r.getScopeType() == CommissionScopeType.TECHNICIAN
                            && technicianId.equals(r.getScopeTechnicianId()));
        }
        if (winner.isEmpty() && serviceId != null) {
            winner = pickLatestCommission(
                    effectiveRules,
                    r -> r.getScopeType() == CommissionScopeType.SERVICE && serviceId.equals(r.getScopeServiceId()));
        }
        if (winner.isEmpty() && categoryId != null) {
            winner = pickLatestCommission(
                    effectiveRules,
                    r -> r.getScopeType() == CommissionScopeType.CATEGORY && categoryId.equals(r.getScopeCategoryId()));
        }
        if (winner.isEmpty()) {
            winner = pickLatestCommission(effectiveRules, r -> r.getScopeType() == CommissionScopeType.GLOBAL);
        }

        CommissionRuleEntity resolved = winner.orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "COMMISSION_RULE_NOT_FOUND",
                "No approved effective commission rule found at " + atTime));

        boolean repeatApplied = repeatBooking && resolved.getRepeatRateBps() != null;
        int effectiveRate = repeatApplied ? resolved.getRepeatRateBps() : resolved.getRateBps();

        return new ResolvedCommissionDto(
                resolved.getId(),
                resolved.getVersion(),
                resolved.getScopeType(),
                effectiveRate,
                resolved.getRateBps(),
                resolved.getRepeatRateBps(),
                repeatApplied,
                resolved.isIncludeVisitFeeInBase(),
                resolved.isIncludeMaterialsInBase(),
                resolved.getMinAllowedBps(),
                resolved.getMaxAllowedBps(),
                resolved.getEffectiveFrom(),
                resolved.getEffectiveTo());
    }

    @Override
    @Transactional(readOnly = true)
    public ResolvedVisitFeeDto resolveVisitFee(UUID serviceId, UUID areaId, Instant atTime) {
        List<ServiceFeeConfigEntity> effectiveFees =
                feeConfigRepository.findByServiceIdAndApprovalStatus(serviceId, PolicyApprovalStatus.APPROVED).stream()
                        .filter(fee -> isEffectiveAt(fee.getEffectiveFrom(), fee.getEffectiveTo(), atTime))
                        .toList();

        Optional<ServiceFeeConfigEntity> winner = Optional.empty();
        if (areaId != null) {
            winner = effectiveFees.stream()
                    .filter(f -> areaId.equals(f.getAreaId()))
                    .max(VISIT_FEE_ORDER);
        }
        if (winner.isEmpty()) {
            winner = effectiveFees.stream().filter(f -> f.getAreaId() == null).max(VISIT_FEE_ORDER);
        }

        ServiceFeeConfigEntity resolved = winner.orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "VISIT_FEE_CONFIG_NOT_FOUND",
                "No approved effective visiting fee configuration found for service " + serviceId + " at " + atTime));

        return new ResolvedVisitFeeDto(
                resolved.getId(),
                resolved.getVersion(),
                resolved.getServiceId(),
                resolved.getAreaId(),
                resolved.getVisitingFeePaise(),
                resolved.isEnabled(),
                resolved.isCommissionable(),
                resolved.isVisitFeeAdjustableInQuote(),
                resolved.isPlaceholderFee(),
                resolved.getDisplayNote(),
                resolved.getEffectiveFrom(),
                resolved.getEffectiveTo());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<CancellationActorType, ResolvedCancellationDto> resolveCancellationPolicies(
            UUID serviceId, UUID areaId, Instant atTime) {
        List<CancellationPolicyEntity> effectivePolicies =
                cancellationPolicyRepository.findByApprovalStatus(PolicyApprovalStatus.APPROVED).stream()
                        .filter(p -> isEffectiveAt(p.getEffectiveFrom(), p.getEffectiveTo(), atTime))
                        .toList();

        Map<CancellationActorType, ResolvedCancellationDto> resolved = new EnumMap<>(CancellationActorType.class);
        for (CancellationActorType actorType : CancellationActorType.values()) {
            List<CancellationPolicyEntity> actorPolicies = effectivePolicies.stream()
                    .filter(p -> p.getActorType() == actorType)
                    .toList();
            findBestCancellation(actorPolicies, serviceId, areaId)
                    .ifPresent(policy -> resolved.put(actorType, toResolvedCancellation(policy)));
        }
        return resolved;
    }

    private Optional<CommissionRuleEntity> pickLatestCommission(
            List<CommissionRuleEntity> rules, java.util.function.Predicate<CommissionRuleEntity> matcher) {
        return rules.stream().filter(matcher).max(COMMISSION_ORDER);
    }

    private Optional<CancellationPolicyEntity> findBestCancellation(
            List<CancellationPolicyEntity> actorPolicies, UUID serviceId, UUID areaId) {
        if (serviceId != null && areaId != null) {
            Optional<CancellationPolicyEntity> exact = actorPolicies.stream()
                    .filter(p -> serviceId.equals(p.getServiceId()) && areaId.equals(p.getAreaId()))
                    .max(CANCELLATION_ORDER);
            if (exact.isPresent()) {
                return exact;
            }
        }
        if (serviceId != null) {
            Optional<CancellationPolicyEntity> byService = actorPolicies.stream()
                    .filter(p -> serviceId.equals(p.getServiceId()) && p.getAreaId() == null)
                    .max(CANCELLATION_ORDER);
            if (byService.isPresent()) {
                return byService;
            }
        }
        if (areaId != null) {
            Optional<CancellationPolicyEntity> byArea = actorPolicies.stream()
                    .filter(p -> p.getServiceId() == null && areaId.equals(p.getAreaId()))
                    .max(CANCELLATION_ORDER);
            if (byArea.isPresent()) {
                return byArea;
            }
        }
        return actorPolicies.stream()
                .filter(p -> Objects.isNull(p.getServiceId()) && Objects.isNull(p.getAreaId()))
                .max(CANCELLATION_ORDER);
    }

    private boolean isEffectiveAt(Instant effectiveFrom, Instant effectiveTo, Instant atTime) {
        return !effectiveFrom.isAfter(atTime) && (effectiveTo == null || effectiveTo.isAfter(atTime));
    }

    private ResolvedCancellationDto toResolvedCancellation(CancellationPolicyEntity entity) {
        return new ResolvedCancellationDto(
                entity.getId(),
                entity.getVersion(),
                entity.getActorType(),
                entity.getServiceId(),
                entity.getAreaId(),
                entity.isFeeEnabled(),
                entity.getFreeWindowMinutes(),
                entity.getNoShowWaitMinutes(),
                entity.getLateFeePaise(),
                entity.getLateFeeBpsOfVisitFee(),
                entity.getCollectionMode(),
                entity.getTechCancelReviewThreshold(),
                entity.getTechCancelReviewWindowDays(),
                entity.getNotificationText(),
                entity.getEffectiveFrom(),
                entity.getEffectiveTo());
    }
}
