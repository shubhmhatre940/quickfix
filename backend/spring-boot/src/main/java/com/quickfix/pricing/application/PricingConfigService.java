package com.quickfix.pricing.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.pricing.api.CancellationActorType;
import com.quickfix.pricing.api.CommissionScopeType;
import com.quickfix.pricing.api.PolicyApprovalStatus;
import com.quickfix.pricing.domain.CancellationPolicyEntity;
import com.quickfix.pricing.domain.CommissionRuleEntity;
import com.quickfix.pricing.domain.ServiceFeeConfigEntity;
import com.quickfix.pricing.repository.CancellationPolicyRepository;
import com.quickfix.pricing.repository.CommissionRuleRepository;
import com.quickfix.pricing.repository.ServiceFeeConfigRepository;
import com.quickfix.pricing.web.dto.ApprovePolicyRequest;
import com.quickfix.pricing.web.dto.CancellationPolicyResponse;
import com.quickfix.pricing.web.dto.CommissionRuleResponse;
import com.quickfix.pricing.web.dto.CreateCancellationPolicyRequest;
import com.quickfix.pricing.web.dto.CreateCommissionRuleRequest;
import com.quickfix.pricing.web.dto.UpsertVisitFeeRequest;
import com.quickfix.pricing.web.dto.VisitFeeConfigResponse;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PricingConfigService {

    private static final String SYSTEM_SEED_ACTOR = "System Seed";
    private static final String RECORDED_MANUAL_COLLECTION = "RECORDED_MANUAL";

    private final ServiceFeeConfigRepository feeConfigRepository;
    private final CommissionRuleRepository commissionRuleRepository;
    private final CancellationPolicyRepository cancellationPolicyRepository;
    private final CatalogueLookupService catalogueLookupService;
    private final IdentityAdminSummaryService identityAdminSummaryService;
    private final AuditService auditService;
    private final Clock clock;

    public PricingConfigService(
            ServiceFeeConfigRepository feeConfigRepository,
            CommissionRuleRepository commissionRuleRepository,
            CancellationPolicyRepository cancellationPolicyRepository,
            CatalogueLookupService catalogueLookupService,
            IdentityAdminSummaryService identityAdminSummaryService,
            AuditService auditService,
            Clock clock) {
        this.feeConfigRepository = feeConfigRepository;
        this.commissionRuleRepository = commissionRuleRepository;
        this.cancellationPolicyRepository = cancellationPolicyRepository;
        this.catalogueLookupService = catalogueLookupService;
        this.identityAdminSummaryService = identityAdminSummaryService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<VisitFeeConfigResponse> listVisitFees(UUID serviceId, UUID areaId) {
        List<ServiceFeeConfigEntity> rows = serviceId == null
                ? feeConfigRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc()
                : feeConfigRepository.findByServiceIdOrderByEffectiveFromDescVersionDescCreatedAtDesc(serviceId);
        if (areaId != null) {
            rows = rows.stream().filter(r -> areaId.equals(r.getAreaId())).toList();
        }
        return mapVisitFeeResponses(rows);
    }

    @Transactional
    public VisitFeeConfigResponse createVisitFeeVersion(
            UUID serviceId, UpsertVisitFeeRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateEffectiveWindow(request.effectiveFrom(), request.effectiveTo());
        if (catalogueLookupService.findServiceById(serviceId).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found");
        }
        if (request.areaId() != null && !catalogueLookupService.areaExists(request.areaId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "AREA_NOT_FOUND", "Service area not found");
        }

        List<ServiceFeeConfigEntity> previousVersions = request.areaId() == null
                ? feeConfigRepository.findByServiceIdAndAreaIdIsNullOrderByVersionDesc(serviceId)
                : feeConfigRepository.findByServiceIdAndAreaIdOrderByVersionDesc(serviceId, request.areaId());
        ServiceFeeConfigEntity previous = previousVersions.isEmpty() ? null : previousVersions.getFirst();
        int nextVersion = previous == null ? 1 : previous.getVersion() + 1;

        Instant now = Instant.now(clock);
        PolicyApprovalStatus status = request.requiresSecondApprover()
                ? PolicyApprovalStatus.PENDING_SECOND_APPROVAL
                : PolicyApprovalStatus.APPROVED;
        UUID approvedBy = status == PolicyApprovalStatus.APPROVED ? principal.userId() : null;
        Instant approvedAt = status == PolicyApprovalStatus.APPROVED ? now : null;

        ServiceFeeConfigEntity entity = new ServiceFeeConfigEntity(
                UUID.randomUUID(),
                serviceId,
                request.areaId(),
                nextVersion,
                request.visitingFeePaise(),
                request.enabled(),
                request.commissionable(),
                request.visitFeeAdjustableInQuote(),
                request.placeholderFee(),
                request.displayNote(),
                request.effectiveFrom(),
                request.effectiveTo(),
                status,
                request.requiresSecondApprover(),
                approvedBy,
                approvedAt,
                request.changeReason().trim(),
                principal.userId(),
                now);
        feeConfigRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "VISIT_FEE_CONFIG_VERSION_CREATED",
                "SERVICE_FEE_CONFIG",
                entity.getId().toString(),
                previous == null ? null : visitFeeSnapshot(previous),
                visitFeeSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));

        return mapVisitFeeResponses(List.of(entity)).getFirst();
    }

    @Transactional
    public VisitFeeConfigResponse approveVisitFee(
            UUID configId, ApprovePolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        ServiceFeeConfigEntity entity = feeConfigRepository
                .findById(configId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "VISIT_FEE_CONFIG_NOT_FOUND", "Visit fee configuration not found"));
        ensurePendingAndDistinctApprover(entity.getApprovalStatus(), entity.getChangedBy(), principal.userId());

        Map<String, Object> beforeState = visitFeeSnapshot(entity);
        entity.approve(principal.userId(), Instant.now(clock));
        feeConfigRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "VISIT_FEE_CONFIG_APPROVED",
                "SERVICE_FEE_CONFIG",
                entity.getId().toString(),
                beforeState,
                visitFeeSnapshot(entity),
                request.approvalNote().trim(),
                sourceIp,
                principal.sessionId()));

        return mapVisitFeeResponses(List.of(entity)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<CommissionRuleResponse> listCommissionRules(CommissionScopeType scopeType) {
        List<CommissionRuleEntity> rows = scopeType == null
                ? commissionRuleRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc()
                : commissionRuleRepository.findByScopeTypeOrderByEffectiveFromDescVersionDescCreatedAtDesc(scopeType);
        return mapCommissionResponses(rows);
    }

    @Transactional
    public CommissionRuleResponse createCommissionRule(
            CreateCommissionRuleRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateEffectiveWindow(request.effectiveFrom(), request.effectiveTo());
        validateCommissionScope(request);

        Instant now = Instant.now(clock);
        Bounds allowedBounds = resolveCommissionBounds(request, now);
        validateRateInBounds("rateBps", request.rateBps(), allowedBounds);
        if (request.repeatRateBps() != null) {
            validateRateInBounds("repeatRateBps", request.repeatRateBps(), allowedBounds);
        }

        List<CommissionRuleEntity> matchingScope =
                commissionRuleRepository
                        .findByScopeTypeOrderByEffectiveFromDescVersionDescCreatedAtDesc(request.scopeType())
                        .stream()
                        .filter(existing -> sameCommissionScope(existing, request))
                        .toList();
        CommissionRuleEntity previous = matchingScope.stream()
                .max(Comparator.comparingInt(CommissionRuleEntity::getVersion))
                .orElse(null);
        int nextVersion = previous == null ? 1 : previous.getVersion() + 1;

        PolicyApprovalStatus status = request.requiresSecondApprover()
                ? PolicyApprovalStatus.PENDING_SECOND_APPROVAL
                : PolicyApprovalStatus.APPROVED;
        UUID approvedBy = status == PolicyApprovalStatus.APPROVED ? principal.userId() : null;
        Instant approvedAt = status == PolicyApprovalStatus.APPROVED ? now : null;

        CommissionRuleEntity entity = new CommissionRuleEntity(
                UUID.randomUUID(),
                request.scopeType(),
                request.scopeCategoryId(),
                request.scopeServiceId(),
                request.scopeTechnicianId(),
                nextVersion,
                request.rateBps(),
                allowedBounds.minBps(),
                allowedBounds.maxBps(),
                request.repeatRateBps(),
                request.includeVisitFeeInBase(),
                request.includeMaterialsInBase(),
                request.effectiveFrom(),
                request.effectiveTo(),
                status,
                request.requiresSecondApprover(),
                approvedBy,
                approvedAt,
                request.changeReason().trim(),
                principal.userId(),
                now);
        commissionRuleRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "COMMISSION_RULE_VERSION_CREATED",
                "COMMISSION_RULE",
                entity.getId().toString(),
                previous == null ? null : commissionSnapshot(previous),
                commissionSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));

        return mapCommissionResponses(List.of(entity)).getFirst();
    }

    @Transactional
    public CommissionRuleResponse approveCommissionRule(
            UUID ruleId, ApprovePolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        CommissionRuleEntity entity = commissionRuleRepository
                .findById(ruleId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "COMMISSION_RULE_NOT_FOUND", "Commission rule not found"));
        ensurePendingAndDistinctApprover(entity.getApprovalStatus(), entity.getChangedBy(), principal.userId());

        Map<String, Object> beforeState = commissionSnapshot(entity);
        entity.approve(principal.userId(), Instant.now(clock));
        commissionRuleRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "COMMISSION_RULE_APPROVED",
                "COMMISSION_RULE",
                entity.getId().toString(),
                beforeState,
                commissionSnapshot(entity),
                request.approvalNote().trim(),
                sourceIp,
                principal.sessionId()));

        return mapCommissionResponses(List.of(entity)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<CancellationPolicyResponse> listCancellationPolicies(CancellationActorType actorType) {
        List<CancellationPolicyEntity> rows = actorType == null
                ? cancellationPolicyRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc()
                : cancellationPolicyRepository.findByActorTypeOrderByEffectiveFromDescVersionDescCreatedAtDesc(
                        actorType);
        return mapCancellationResponses(rows);
    }

    @Transactional
    public CancellationPolicyResponse createCancellationPolicy(
            CreateCancellationPolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateEffectiveWindow(request.effectiveFrom(), request.effectiveTo());
        if (request.serviceId() != null
                && catalogueLookupService.findServiceById(request.serviceId()).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found");
        }
        if (request.areaId() != null && !catalogueLookupService.areaExists(request.areaId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "AREA_NOT_FOUND", "Service area not found");
        }

        List<CancellationPolicyEntity> matchingScope =
                cancellationPolicyRepository
                        .findByActorTypeOrderByEffectiveFromDescVersionDescCreatedAtDesc(request.actorType())
                        .stream()
                        .filter(existing -> Objects.equals(existing.getServiceId(), request.serviceId())
                                && Objects.equals(existing.getAreaId(), request.areaId()))
                        .toList();
        CancellationPolicyEntity previous = matchingScope.stream()
                .max(Comparator.comparingInt(CancellationPolicyEntity::getVersion))
                .orElse(null);
        int nextVersion = previous == null ? 1 : previous.getVersion() + 1;

        Instant now = Instant.now(clock);
        PolicyApprovalStatus status = request.requiresSecondApprover()
                ? PolicyApprovalStatus.PENDING_SECOND_APPROVAL
                : PolicyApprovalStatus.APPROVED;
        UUID approvedBy = status == PolicyApprovalStatus.APPROVED ? principal.userId() : null;
        Instant approvedAt = status == PolicyApprovalStatus.APPROVED ? now : null;

        CancellationPolicyEntity entity = new CancellationPolicyEntity(
                UUID.randomUUID(),
                request.actorType(),
                request.serviceId(),
                request.areaId(),
                nextVersion,
                request.feeEnabled(),
                request.freeWindowMinutes(),
                request.noShowWaitMinutes(),
                request.lateFeePaise(),
                request.lateFeeBpsOfVisitFee(),
                RECORDED_MANUAL_COLLECTION,
                request.techCancelReviewThreshold(),
                request.techCancelReviewWindowDays(),
                request.notificationText().trim(),
                request.effectiveFrom(),
                request.effectiveTo(),
                status,
                request.requiresSecondApprover(),
                approvedBy,
                approvedAt,
                request.changeReason().trim(),
                principal.userId(),
                now);
        cancellationPolicyRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CANCELLATION_POLICY_VERSION_CREATED",
                "CANCELLATION_POLICY",
                entity.getId().toString(),
                previous == null ? null : cancellationSnapshot(previous),
                cancellationSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));

        return mapCancellationResponses(List.of(entity)).getFirst();
    }

    @Transactional
    public CancellationPolicyResponse approveCancellationPolicy(
            UUID policyId, ApprovePolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        CancellationPolicyEntity entity = cancellationPolicyRepository
                .findById(policyId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "CANCELLATION_POLICY_NOT_FOUND", "Cancellation policy not found"));
        ensurePendingAndDistinctApprover(entity.getApprovalStatus(), entity.getChangedBy(), principal.userId());

        Map<String, Object> beforeState = cancellationSnapshot(entity);
        entity.approve(principal.userId(), Instant.now(clock));
        cancellationPolicyRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CANCELLATION_POLICY_APPROVED",
                "CANCELLATION_POLICY",
                entity.getId().toString(),
                beforeState,
                cancellationSnapshot(entity),
                request.approvalNote().trim(),
                sourceIp,
                principal.sessionId()));

        return mapCancellationResponses(List.of(entity)).getFirst();
    }

    private void validateEffectiveWindow(Instant effectiveFrom, Instant effectiveTo) {
        if (effectiveTo != null && !effectiveTo.isAfter(effectiveFrom)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_EFFECTIVE_WINDOW",
                    "effectiveTo must be strictly after effectiveFrom");
        }
    }

    private void validateCommissionScope(CreateCommissionRuleRequest req) {
        switch (req.scopeType()) {
            case GLOBAL -> {
                if (req.scopeCategoryId() != null || req.scopeServiceId() != null || req.scopeTechnicianId() != null) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "VALIDATION_FAILED",
                            "GLOBAL commission rule must not specify category, service, or technician IDs");
                }
            }
            case CATEGORY -> {
                if (req.scopeCategoryId() == null || req.scopeServiceId() != null || req.scopeTechnicianId() != null) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "VALIDATION_FAILED",
                            "CATEGORY commission rule requires scopeCategoryId only");
                }
                if (!catalogueLookupService.categoryExists(req.scopeCategoryId())) {
                    throw new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Category not found");
                }
            }
            case SERVICE -> {
                if (req.scopeServiceId() == null || req.scopeCategoryId() != null || req.scopeTechnicianId() != null) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "VALIDATION_FAILED",
                            "SERVICE commission rule requires scopeServiceId only");
                }
                if (catalogueLookupService.findServiceById(req.scopeServiceId()).isEmpty()) {
                    throw new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found");
                }
            }
            case TECHNICIAN -> {
                if (req.scopeTechnicianId() == null || req.scopeCategoryId() != null || req.scopeServiceId() != null) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "VALIDATION_FAILED",
                            "TECHNICIAN commission rule requires scopeTechnicianId only");
                }
                if (!identityAdminSummaryService.technicianExists(req.scopeTechnicianId())) {
                    throw new ApiException(HttpStatus.NOT_FOUND, "TECHNICIAN_NOT_FOUND", "Technician not found");
                }
            }
            case TECHNICIAN_SERVICE -> {
                if (req.scopeTechnicianId() == null || req.scopeServiceId() == null || req.scopeCategoryId() != null) {
                    throw new ApiException(
                            HttpStatus.BAD_REQUEST,
                            "VALIDATION_FAILED",
                            "TECHNICIAN_SERVICE rule requires both scopeTechnicianId and scopeServiceId");
                }
                if (!identityAdminSummaryService.technicianExists(req.scopeTechnicianId())) {
                    throw new ApiException(HttpStatus.NOT_FOUND, "TECHNICIAN_NOT_FOUND", "Technician not found");
                }
                if (catalogueLookupService.findServiceById(req.scopeServiceId()).isEmpty()) {
                    throw new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found");
                }
            }
            default -> throw new ApiException(
                    HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Unsupported commission scope type");
        }
    }

    private Bounds resolveCommissionBounds(CreateCommissionRuleRequest request, Instant now) {
        List<CommissionRuleEntity> approvedGlobals =
                commissionRuleRepository.findByScopeTypeAndApprovalStatusOrderByEffectiveFromDescVersionDesc(
                        CommissionScopeType.GLOBAL, PolicyApprovalStatus.APPROVED);
        Optional<CommissionRuleEntity> activeGlobal = approvedGlobals.stream()
                .filter(g -> !g.getEffectiveFrom().isAfter(now)
                        && (g.getEffectiveTo() == null || g.getEffectiveTo().isAfter(now)))
                .findFirst()
                .or(() -> approvedGlobals.stream().findFirst());

        if (request.scopeType() == CommissionScopeType.GLOBAL) {
            Integer minBps = request.minAllowedBps() != null
                    ? request.minAllowedBps()
                    : activeGlobal.map(CommissionRuleEntity::getMinAllowedBps).orElse(null);
            Integer maxBps = request.maxAllowedBps() != null
                    ? request.maxAllowedBps()
                    : activeGlobal.map(CommissionRuleEntity::getMaxAllowedBps).orElse(null);
            if (minBps == null || maxBps == null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_FAILED",
                        "minAllowedBps and maxAllowedBps are required for the initial GLOBAL commission rule");
            }
            if (minBps > maxBps) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_FAILED",
                        "minAllowedBps must be less than or equal to maxAllowedBps");
            }
            return new Bounds(minBps, maxBps);
        }

        CommissionRuleEntity global = activeGlobal.orElseThrow(() -> new ApiException(
                HttpStatus.BAD_REQUEST,
                "GLOBAL_COMMISSION_REQUIRED",
                "An approved GLOBAL commission rule defining allowed bounds must exist before creating overrides"));
        return new Bounds(global.getMinAllowedBps(), global.getMaxAllowedBps());
    }

    private void validateRateInBounds(String fieldName, int rateBps, Bounds bounds) {
        if (rateBps < bounds.minBps() || rateBps > bounds.maxBps()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "COMMISSION_RATE_OUT_OF_BOUNDS",
                    String.format(
                            Locale.ROOT,
                            "%s=%d bps (%.2f%%) is outside the configured allowed range %d–%d bps (%.2f%%–%.2f%%)",
                            fieldName,
                            rateBps,
                            rateBps / 100.0,
                            bounds.minBps(),
                            bounds.maxBps(),
                            bounds.minBps() / 100.0,
                            bounds.maxBps() / 100.0));
        }
    }

    private boolean sameCommissionScope(CommissionRuleEntity existing, CreateCommissionRuleRequest req) {
        return existing.getScopeType() == req.scopeType()
                && Objects.equals(existing.getScopeCategoryId(), req.scopeCategoryId())
                && Objects.equals(existing.getScopeServiceId(), req.scopeServiceId())
                && Objects.equals(existing.getScopeTechnicianId(), req.scopeTechnicianId());
    }

    private void ensurePendingAndDistinctApprover(PolicyApprovalStatus status, UUID createdBy, UUID approverUserId) {
        if (status != PolicyApprovalStatus.PENDING_SECOND_APPROVAL) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "POLICY_NOT_PENDING", "Policy version is not awaiting second approval");
        }
        if (createdBy != null && createdBy.equals(approverUserId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "SECOND_APPROVER_MUST_DIFFER",
                    "A different Super Admin must approve a change flagged for second approval");
        }
    }

    private List<VisitFeeConfigResponse> mapVisitFeeResponses(List<ServiceFeeConfigEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> serviceIds = new HashSet<>();
        Set<UUID> areaIds = new HashSet<>();
        Set<UUID> userIds = new HashSet<>();
        for (ServiceFeeConfigEntity row : rows) {
            serviceIds.add(row.getServiceId());
            if (row.getAreaId() != null) {
                areaIds.add(row.getAreaId());
            }
            if (row.getChangedBy() != null) {
                userIds.add(row.getChangedBy());
            }
            if (row.getApprovedBy() != null) {
                userIds.add(row.getApprovedBy());
            }
        }
        Map<UUID, String> serviceNames = catalogueLookupService.findServiceEnglishNames(serviceIds);
        Map<UUID, String> areaNames = catalogueLookupService.findAreaNames(areaIds);
        Map<UUID, String> userNames = identityAdminSummaryService.findDisplayNamesByIds(userIds);

        return rows.stream()
                .map(row -> new VisitFeeConfigResponse(
                        row.getId(),
                        row.getServiceId(),
                        serviceNames.getOrDefault(
                                row.getServiceId(), row.getServiceId().toString()),
                        row.getAreaId(),
                        row.getAreaId() == null ? "All Areas (Default)" : areaNames.getOrDefault(row.getAreaId(), ""),
                        row.getVersion(),
                        row.getVisitingFeePaise(),
                        row.isEnabled(),
                        row.isCommissionable(),
                        row.isVisitFeeAdjustableInQuote(),
                        row.isPlaceholderFee(),
                        row.getDisplayNote(),
                        row.getEffectiveFrom(),
                        row.getEffectiveTo(),
                        row.getApprovalStatus(),
                        row.isRequiresSecondApprover(),
                        row.getApprovedBy() == null ? null : resolveActorName(row.getApprovedBy(), userNames),
                        row.getApprovedAt(),
                        row.getChangeReason(),
                        resolveActorName(row.getChangedBy(), userNames),
                        row.getCreatedAt()))
                .toList();
    }

    private List<CommissionRuleResponse> mapCommissionResponses(List<CommissionRuleEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> categoryIds = new HashSet<>();
        Set<UUID> serviceIds = new HashSet<>();
        Set<UUID> userIds = new HashSet<>();
        for (CommissionRuleEntity row : rows) {
            if (row.getScopeCategoryId() != null) {
                categoryIds.add(row.getScopeCategoryId());
            }
            if (row.getScopeServiceId() != null) {
                serviceIds.add(row.getScopeServiceId());
            }
            if (row.getScopeTechnicianId() != null) {
                userIds.add(row.getScopeTechnicianId());
            }
            if (row.getChangedBy() != null) {
                userIds.add(row.getChangedBy());
            }
            if (row.getApprovedBy() != null) {
                userIds.add(row.getApprovedBy());
            }
        }
        Map<UUID, String> categoryNames = catalogueLookupService.findCategoryEnglishNames(categoryIds);
        Map<UUID, String> serviceNames = catalogueLookupService.findServiceEnglishNames(serviceIds);
        Map<UUID, String> userNames = identityAdminSummaryService.findDisplayNamesByIds(userIds);

        return rows.stream()
                .map(row -> new CommissionRuleResponse(
                        row.getId(),
                        row.getScopeType(),
                        row.getScopeCategoryId(),
                        row.getScopeCategoryId() == null
                                ? null
                                : categoryNames.getOrDefault(
                                        row.getScopeCategoryId(),
                                        row.getScopeCategoryId().toString()),
                        row.getScopeServiceId(),
                        row.getScopeServiceId() == null
                                ? null
                                : serviceNames.getOrDefault(
                                        row.getScopeServiceId(),
                                        row.getScopeServiceId().toString()),
                        row.getScopeTechnicianId(),
                        row.getScopeTechnicianId() == null
                                ? null
                                : userNames.getOrDefault(
                                        row.getScopeTechnicianId(),
                                        row.getScopeTechnicianId().toString()),
                        row.getVersion(),
                        row.getRateBps(),
                        row.getMinAllowedBps(),
                        row.getMaxAllowedBps(),
                        row.getRepeatRateBps(),
                        row.isIncludeVisitFeeInBase(),
                        row.isIncludeMaterialsInBase(),
                        row.getEffectiveFrom(),
                        row.getEffectiveTo(),
                        row.getApprovalStatus(),
                        row.isRequiresSecondApprover(),
                        row.getApprovedBy() == null ? null : resolveActorName(row.getApprovedBy(), userNames),
                        row.getApprovedAt(),
                        row.getChangeReason(),
                        resolveActorName(row.getChangedBy(), userNames),
                        row.getCreatedAt()))
                .toList();
    }

    private List<CancellationPolicyResponse> mapCancellationResponses(List<CancellationPolicyEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> serviceIds = new HashSet<>();
        Set<UUID> areaIds = new HashSet<>();
        Set<UUID> userIds = new HashSet<>();
        for (CancellationPolicyEntity row : rows) {
            if (row.getServiceId() != null) {
                serviceIds.add(row.getServiceId());
            }
            if (row.getAreaId() != null) {
                areaIds.add(row.getAreaId());
            }
            if (row.getChangedBy() != null) {
                userIds.add(row.getChangedBy());
            }
            if (row.getApprovedBy() != null) {
                userIds.add(row.getApprovedBy());
            }
        }
        Map<UUID, String> serviceNames = catalogueLookupService.findServiceEnglishNames(serviceIds);
        Map<UUID, String> areaNames = catalogueLookupService.findAreaNames(areaIds);
        Map<UUID, String> userNames = identityAdminSummaryService.findDisplayNamesByIds(userIds);

        return rows.stream()
                .map(row -> new CancellationPolicyResponse(
                        row.getId(),
                        row.getActorType(),
                        row.getServiceId(),
                        row.getServiceId() == null
                                ? "All Services"
                                : serviceNames.getOrDefault(
                                        row.getServiceId(), row.getServiceId().toString()),
                        row.getAreaId(),
                        row.getAreaId() == null
                                ? "All Areas"
                                : areaNames.getOrDefault(
                                        row.getAreaId(), row.getAreaId().toString()),
                        row.getVersion(),
                        row.isFeeEnabled(),
                        row.getFreeWindowMinutes(),
                        row.getNoShowWaitMinutes(),
                        row.getLateFeePaise(),
                        row.getLateFeeBpsOfVisitFee(),
                        row.getCollectionMode(),
                        row.getTechCancelReviewThreshold(),
                        row.getTechCancelReviewWindowDays(),
                        row.getNotificationText(),
                        row.getEffectiveFrom(),
                        row.getEffectiveTo(),
                        row.getApprovalStatus(),
                        row.isRequiresSecondApprover(),
                        row.getApprovedBy() == null ? null : resolveActorName(row.getApprovedBy(), userNames),
                        row.getApprovedAt(),
                        row.getChangeReason(),
                        resolveActorName(row.getChangedBy(), userNames),
                        row.getCreatedAt()))
                .toList();
    }

    private String resolveActorName(UUID actorId, Map<UUID, String> userNames) {
        if (actorId == null) {
            return SYSTEM_SEED_ACTOR;
        }
        return userNames.getOrDefault(actorId, actorId.toString());
    }

    private Map<String, Object> visitFeeSnapshot(ServiceFeeConfigEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("serviceId", e.getServiceId().toString());
        map.put("areaId", e.getAreaId() != null ? e.getAreaId().toString() : null);
        map.put("version", e.getVersion());
        map.put("visitingFeePaise", e.getVisitingFeePaise());
        map.put("enabled", e.isEnabled());
        map.put("commissionable", e.isCommissionable());
        map.put("visitFeeAdjustableInQuote", e.isVisitFeeAdjustableInQuote());
        map.put("placeholderFee", e.isPlaceholderFee());
        map.put("effectiveFrom", e.getEffectiveFrom().toString());
        map.put("effectiveTo", e.getEffectiveTo() != null ? e.getEffectiveTo().toString() : null);
        map.put("approvalStatus", e.getApprovalStatus().name());
        return map;
    }

    private Map<String, Object> commissionSnapshot(CommissionRuleEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("scopeType", e.getScopeType().name());
        map.put(
                "scopeCategoryId",
                e.getScopeCategoryId() != null ? e.getScopeCategoryId().toString() : null);
        map.put(
                "scopeServiceId",
                e.getScopeServiceId() != null ? e.getScopeServiceId().toString() : null);
        map.put(
                "scopeTechnicianId",
                e.getScopeTechnicianId() != null ? e.getScopeTechnicianId().toString() : null);
        map.put("version", e.getVersion());
        map.put("rateBps", e.getRateBps());
        map.put("minAllowedBps", e.getMinAllowedBps());
        map.put("maxAllowedBps", e.getMaxAllowedBps());
        map.put("repeatRateBps", e.getRepeatRateBps());
        map.put("includeVisitFeeInBase", e.isIncludeVisitFeeInBase());
        map.put("includeMaterialsInBase", e.isIncludeMaterialsInBase());
        map.put("effectiveFrom", e.getEffectiveFrom().toString());
        map.put("effectiveTo", e.getEffectiveTo() != null ? e.getEffectiveTo().toString() : null);
        map.put("approvalStatus", e.getApprovalStatus().name());
        return map;
    }

    private Map<String, Object> cancellationSnapshot(CancellationPolicyEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("actorType", e.getActorType().name());
        map.put("serviceId", e.getServiceId() != null ? e.getServiceId().toString() : null);
        map.put("areaId", e.getAreaId() != null ? e.getAreaId().toString() : null);
        map.put("version", e.getVersion());
        map.put("feeEnabled", e.isFeeEnabled());
        map.put("freeWindowMinutes", e.getFreeWindowMinutes());
        map.put("noShowWaitMinutes", e.getNoShowWaitMinutes());
        map.put("lateFeePaise", e.getLateFeePaise());
        map.put("lateFeeBpsOfVisitFee", e.getLateFeeBpsOfVisitFee());
        map.put("collectionMode", e.getCollectionMode());
        map.put("techCancelReviewThreshold", e.getTechCancelReviewThreshold());
        map.put("techCancelReviewWindowDays", e.getTechCancelReviewWindowDays());
        map.put("effectiveFrom", e.getEffectiveFrom().toString());
        map.put("effectiveTo", e.getEffectiveTo() != null ? e.getEffectiveTo().toString() : null);
        map.put("approvalStatus", e.getApprovalStatus().name());
        return map;
    }

    private record Bounds(int minBps, int maxBps) {}
}
