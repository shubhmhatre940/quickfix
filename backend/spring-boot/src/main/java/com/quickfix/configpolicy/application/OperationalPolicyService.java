package com.quickfix.configpolicy.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.configpolicy.api.DispatchPolicyView;
import com.quickfix.configpolicy.api.DispatchWaveDto;
import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.configpolicy.api.WarrantyPolicyView;
import com.quickfix.configpolicy.api.WeeklyRemittancePolicyView;
import com.quickfix.configpolicy.domain.DispatchPolicyConfigEntity;
import com.quickfix.configpolicy.domain.TrackingPresencePolicyConfigEntity;
import com.quickfix.configpolicy.domain.WarrantyPolicyConfigEntity;
import com.quickfix.configpolicy.domain.WeeklyRemittancePolicyConfigEntity;
import com.quickfix.configpolicy.repository.DispatchPolicyConfigRepository;
import com.quickfix.configpolicy.repository.TrackingPresencePolicyConfigRepository;
import com.quickfix.configpolicy.repository.WarrantyPolicyConfigRepository;
import com.quickfix.configpolicy.repository.WeeklyRemittancePolicyConfigRepository;
import com.quickfix.configpolicy.web.dto.ApproveOperationalPolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateDispatchPolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateTrackingPresencePolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateWarrantyPolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateWeeklyRemittancePolicyRequest;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperationalPolicyService implements OperationalPolicyLookupService {

    private static final String SYSTEM_SEED_ACTOR = "System Seed";
    private static final TypeReference<List<DispatchWaveDto>> WAVE_LIST_TYPE = new TypeReference<>() {};

    private final DispatchPolicyConfigRepository dispatchRepository;
    private final WarrantyPolicyConfigRepository warrantyRepository;
    private final WeeklyRemittancePolicyConfigRepository remittanceRepository;
    private final TrackingPresencePolicyConfigRepository trackingPolicyRepository;
    private final CatalogueLookupService catalogueLookupService;
    private final IdentityAdminSummaryService identityAdminSummaryService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OperationalPolicyService(
            DispatchPolicyConfigRepository dispatchRepository,
            WarrantyPolicyConfigRepository warrantyRepository,
            WeeklyRemittancePolicyConfigRepository remittanceRepository,
            TrackingPresencePolicyConfigRepository trackingPolicyRepository,
            CatalogueLookupService catalogueLookupService,
            IdentityAdminSummaryService identityAdminSummaryService,
            AuditService auditService,
            ObjectMapper objectMapper,
            Clock clock) {
        this.dispatchRepository = dispatchRepository;
        this.warrantyRepository = warrantyRepository;
        this.remittanceRepository = remittanceRepository;
        this.trackingPolicyRepository = trackingPolicyRepository;
        this.catalogueLookupService = catalogueLookupService;
        this.identityAdminSummaryService = identityAdminSummaryService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DispatchPolicyView> listDispatchPolicies() {
        return mapDispatchViews(dispatchRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc());
    }

    @Override
    @Transactional(readOnly = true)
    public DispatchPolicyView resolveDispatchPolicy(Instant atTime) {
        DispatchPolicyConfigEntity resolved =
                dispatchRepository.findByApprovalStatus(OperationalApprovalStatus.APPROVED).stream()
                        .filter(p -> isEffectiveAt(p.getEffectiveFrom(), p.getEffectiveTo(), atTime))
                        .max(Comparator.comparing(DispatchPolicyConfigEntity::getEffectiveFrom)
                                .thenComparingInt(DispatchPolicyConfigEntity::getVersion)
                                .thenComparing(DispatchPolicyConfigEntity::getCreatedAt))
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND,
                                "DISPATCH_POLICY_NOT_FOUND",
                                "No approved effective dispatch policy found at " + atTime));
        return mapDispatchViews(List.of(resolved)).getFirst();
    }

    @Transactional
    public DispatchPolicyView createDispatchPolicy(
            CreateDispatchPolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateEffectiveWindow(request.effectiveFrom(), request.effectiveTo());
        validateTimezone(request.timezone());
        if (!request.operatingEndLocal().isAfter(request.operatingStartLocal())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_FAILED",
                    "operatingEndLocal must be strictly after operatingStartLocal");
        }
        List<DispatchWaveDto> sortedWaves = validateAndSortWaves(request.waves(), request.maxRadiusKm());

        List<DispatchPolicyConfigEntity> existing =
                dispatchRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();
        DispatchPolicyConfigEntity previous = existing.stream()
                .max(Comparator.comparingInt(DispatchPolicyConfigEntity::getVersion))
                .orElse(null);
        int nextVersion = previous == null ? 1 : previous.getVersion() + 1;

        Instant now = Instant.now(clock);
        OperationalApprovalStatus status = request.requiresSecondApprover()
                ? OperationalApprovalStatus.PENDING_SECOND_APPROVAL
                : OperationalApprovalStatus.APPROVED;
        UUID approvedBy = status == OperationalApprovalStatus.APPROVED ? principal.userId() : null;
        Instant approvedAt = status == OperationalApprovalStatus.APPROVED ? now : null;

        DispatchPolicyConfigEntity entity = new DispatchPolicyConfigEntity(
                UUID.randomUUID(),
                nextVersion,
                serializeWaves(sortedWaves),
                request.maxRadiusKm(),
                request.offerWindowSeconds(),
                request.batchSize(),
                request.operatingStartLocal(),
                request.operatingEndLocal(),
                request.timezone().trim(),
                request.noTechFallback().trim(),
                request.allowOffersWithoutFreshGpsEnabled(),
                request.effectiveFrom(),
                request.effectiveTo(),
                status,
                request.requiresSecondApprover(),
                approvedBy,
                approvedAt,
                request.changeReason().trim(),
                principal.userId(),
                now);
        dispatchRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "DISPATCH_POLICY_VERSION_CREATED",
                "DISPATCH_POLICY",
                entity.getId().toString(),
                previous == null ? null : dispatchSnapshot(previous),
                dispatchSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));

        return mapDispatchViews(List.of(entity)).getFirst();
    }

    @Transactional
    public DispatchPolicyView approveDispatchPolicy(
            UUID policyId, ApproveOperationalPolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        DispatchPolicyConfigEntity entity = dispatchRepository
                .findById(policyId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "DISPATCH_POLICY_NOT_FOUND", "Dispatch policy not found"));
        ensurePendingAndDistinctApprover(entity.getApprovalStatus(), entity.getChangedBy(), principal.userId());

        Map<String, Object> before = dispatchSnapshot(entity);
        entity.approve(principal.userId(), Instant.now(clock));
        dispatchRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "DISPATCH_POLICY_APPROVED",
                "DISPATCH_POLICY",
                entity.getId().toString(),
                before,
                dispatchSnapshot(entity),
                request.approvalNote().trim(),
                sourceIp,
                principal.sessionId()));

        return mapDispatchViews(List.of(entity)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<WarrantyPolicyView> listWarrantyPolicies() {
        return mapWarrantyViews(warrantyRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc());
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyPolicyView resolveWarrantyPolicy(UUID serviceId, Instant atTime) {
        List<WarrantyPolicyConfigEntity> effective =
                warrantyRepository.findByApprovalStatus(OperationalApprovalStatus.APPROVED).stream()
                        .filter(p -> isEffectiveAt(p.getEffectiveFrom(), p.getEffectiveTo(), atTime))
                        .toList();
        Comparator<WarrantyPolicyConfigEntity> order = Comparator.comparing(
                        WarrantyPolicyConfigEntity::getEffectiveFrom)
                .thenComparingInt(WarrantyPolicyConfigEntity::getVersion)
                .thenComparing(WarrantyPolicyConfigEntity::getCreatedAt);

        Optional<WarrantyPolicyConfigEntity> winner = Optional.empty();
        if (serviceId != null) {
            winner = effective.stream()
                    .filter(p -> serviceId.equals(p.getServiceId()))
                    .max(order);
        }
        if (winner.isEmpty()) {
            winner = effective.stream().filter(p -> p.getServiceId() == null).max(order);
        }
        WarrantyPolicyConfigEntity resolved = winner.orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "WARRANTY_POLICY_NOT_FOUND",
                "No approved effective warranty policy found at " + atTime));
        return mapWarrantyViews(List.of(resolved)).getFirst();
    }

    @Transactional
    public WarrantyPolicyView createWarrantyPolicy(
            CreateWarrantyPolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateEffectiveWindow(request.effectiveFrom(), request.effectiveTo());
        if (request.serviceId() != null
                && catalogueLookupService.findServiceById(request.serviceId()).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found");
        }

        List<WarrantyPolicyConfigEntity> previousVersions = request.serviceId() == null
                ? warrantyRepository.findByServiceIdIsNullOrderByVersionDesc()
                : warrantyRepository.findByServiceIdOrderByVersionDesc(request.serviceId());
        WarrantyPolicyConfigEntity previous = previousVersions.isEmpty() ? null : previousVersions.getFirst();
        int nextVersion = previous == null ? 1 : previous.getVersion() + 1;

        Instant now = Instant.now(clock);
        OperationalApprovalStatus status = request.requiresSecondApprover()
                ? OperationalApprovalStatus.PENDING_SECOND_APPROVAL
                : OperationalApprovalStatus.APPROVED;
        UUID approvedBy = status == OperationalApprovalStatus.APPROVED ? principal.userId() : null;
        Instant approvedAt = status == OperationalApprovalStatus.APPROVED ? now : null;

        WarrantyPolicyConfigEntity entity = new WarrantyPolicyConfigEntity(
                UUID.randomUUID(),
                request.serviceId(),
                nextVersion,
                request.durationDays(),
                request.claimWindowDays(),
                request.coveredScope().trim(),
                request.exclusions().trim(),
                request.placeholderText(),
                request.effectiveFrom(),
                request.effectiveTo(),
                status,
                request.requiresSecondApprover(),
                approvedBy,
                approvedAt,
                request.changeReason().trim(),
                principal.userId(),
                now);
        warrantyRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "WARRANTY_POLICY_VERSION_CREATED",
                "WARRANTY_POLICY",
                entity.getId().toString(),
                previous == null ? null : warrantySnapshot(previous),
                warrantySnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));

        return mapWarrantyViews(List.of(entity)).getFirst();
    }

    @Transactional
    public WarrantyPolicyView approveWarrantyPolicy(
            UUID policyId, ApproveOperationalPolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        WarrantyPolicyConfigEntity entity = warrantyRepository
                .findById(policyId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "WARRANTY_POLICY_NOT_FOUND", "Warranty policy not found"));
        ensurePendingAndDistinctApprover(entity.getApprovalStatus(), entity.getChangedBy(), principal.userId());

        Map<String, Object> before = warrantySnapshot(entity);
        entity.approve(principal.userId(), Instant.now(clock));
        warrantyRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "WARRANTY_POLICY_APPROVED",
                "WARRANTY_POLICY",
                entity.getId().toString(),
                before,
                warrantySnapshot(entity),
                request.approvalNote().trim(),
                sourceIp,
                principal.sessionId()));

        return mapWarrantyViews(List.of(entity)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<WeeklyRemittancePolicyView> listWeeklyRemittancePolicies() {
        return mapRemittanceViews(remittanceRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc());
    }

    @Override
    @Transactional(readOnly = true)
    public WeeklyRemittancePolicyView resolveWeeklyRemittancePolicy(Instant atTime) {
        WeeklyRemittancePolicyConfigEntity resolved =
                remittanceRepository.findByApprovalStatus(OperationalApprovalStatus.APPROVED).stream()
                        .filter(p -> isEffectiveAt(p.getEffectiveFrom(), p.getEffectiveTo(), atTime))
                        .max(Comparator.comparing(WeeklyRemittancePolicyConfigEntity::getEffectiveFrom)
                                .thenComparingInt(WeeklyRemittancePolicyConfigEntity::getVersion)
                                .thenComparing(WeeklyRemittancePolicyConfigEntity::getCreatedAt))
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND,
                                "REMITTANCE_POLICY_NOT_FOUND",
                                "No approved effective weekly remittance policy found at " + atTime));
        return mapRemittanceViews(List.of(resolved)).getFirst();
    }

    @Transactional
    public WeeklyRemittancePolicyView createWeeklyRemittancePolicy(
            CreateWeeklyRemittancePolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateEffectiveWindow(request.effectiveFrom(), request.effectiveTo());

        List<WeeklyRemittancePolicyConfigEntity> existing =
                remittanceRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();
        WeeklyRemittancePolicyConfigEntity previous = existing.stream()
                .max(Comparator.comparingInt(WeeklyRemittancePolicyConfigEntity::getVersion))
                .orElse(null);
        int nextVersion = previous == null ? 1 : previous.getVersion() + 1;

        Instant now = Instant.now(clock);
        OperationalApprovalStatus status = request.requiresSecondApprover()
                ? OperationalApprovalStatus.PENDING_SECOND_APPROVAL
                : OperationalApprovalStatus.APPROVED;
        UUID approvedBy = status == OperationalApprovalStatus.APPROVED ? principal.userId() : null;
        Instant approvedAt = status == OperationalApprovalStatus.APPROVED ? now : null;

        WeeklyRemittancePolicyConfigEntity entity = new WeeklyRemittancePolicyConfigEntity(
                UUID.randomUUID(),
                nextVersion,
                request.cutoffDay(),
                request.statementDay(),
                request.dueDay(),
                request.gracePeriodDays(),
                request.requireAdminReviewBeforePause(),
                request.excludeDisputedFromPause(),
                request.officialUpiIdPlaceholder().trim(),
                request.officialBankNote().trim(),
                request.placeholder(),
                request.effectiveFrom(),
                request.effectiveTo(),
                status,
                request.requiresSecondApprover(),
                approvedBy,
                approvedAt,
                request.changeReason().trim(),
                principal.userId(),
                now);
        remittanceRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "REMITTANCE_POLICY_VERSION_CREATED",
                "WEEKLY_REMITTANCE_POLICY",
                entity.getId().toString(),
                previous == null ? null : remittanceSnapshot(previous),
                remittanceSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));

        return mapRemittanceViews(List.of(entity)).getFirst();
    }

    @Transactional
    public WeeklyRemittancePolicyView approveWeeklyRemittancePolicy(
            UUID policyId, ApproveOperationalPolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        WeeklyRemittancePolicyConfigEntity entity = remittanceRepository
                .findById(policyId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "REMITTANCE_POLICY_NOT_FOUND", "Weekly remittance policy not found"));
        ensurePendingAndDistinctApprover(entity.getApprovalStatus(), entity.getChangedBy(), principal.userId());

        Map<String, Object> before = remittanceSnapshot(entity);
        entity.approve(principal.userId(), Instant.now(clock));
        remittanceRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "REMITTANCE_POLICY_APPROVED",
                "WEEKLY_REMITTANCE_POLICY",
                entity.getId().toString(),
                before,
                remittanceSnapshot(entity),
                request.approvalNote().trim(),
                sourceIp,
                principal.sessionId()));

        return mapRemittanceViews(List.of(entity)).getFirst();
    }

    private List<DispatchWaveDto> validateAndSortWaves(List<DispatchWaveDto> waves, int maxRadiusKm) {
        List<DispatchWaveDto> sorted = waves.stream()
                .sorted(Comparator.comparingInt(DispatchWaveDto::wave))
                .toList();
        int previousMaxKm = 0;
        for (int i = 0; i < sorted.size(); i++) {
            DispatchWaveDto wave = sorted.get(i);
            if (wave.wave() != i + 1) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_FAILED",
                        "Dispatch waves must be numbered sequentially starting at 1");
            }
            if (wave.maxKm() <= wave.minKm()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_FAILED",
                        "Wave " + wave.wave() + " maxKm must be strictly greater than minKm");
            }
            if (wave.maxKm() > maxRadiusKm) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_FAILED",
                        "Wave " + wave.wave() + " maxKm cannot exceed maxRadiusKm (" + maxRadiusKm + " km)");
            }
            if (i > 0 && wave.minKm() < previousMaxKm) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_FAILED",
                        "Wave " + wave.wave() + " minKm overlaps previous wave");
            }
            previousMaxKm = wave.maxKm();
        }
        return sorted;
    }

    private String serializeWaves(List<DispatchWaveDto> waves) {
        try {
            return objectMapper.writeValueAsString(waves);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize dispatch waves", ex);
        }
    }

    private List<DispatchWaveDto> deserializeWaves(String json) {
        try {
            return objectMapper.readValue(json, WAVE_LIST_TYPE);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to deserialize dispatch waves", ex);
        }
    }

    private void validateEffectiveWindow(Instant effectiveFrom, Instant effectiveTo) {
        if (effectiveTo != null && !effectiveTo.isAfter(effectiveFrom)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_EFFECTIVE_WINDOW",
                    "effectiveTo must be strictly after effectiveFrom");
        }
    }

    private void validateTimezone(String timezone) {
        try {
            ZoneId.of(timezone.trim());
        } catch (DateTimeException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Invalid IANA timezone: " + timezone);
        }
    }

    private void ensurePendingAndDistinctApprover(
            OperationalApprovalStatus status, UUID createdBy, UUID approverUserId) {
        if (status != OperationalApprovalStatus.PENDING_SECOND_APPROVAL) {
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

    private boolean isEffectiveAt(Instant effectiveFrom, Instant effectiveTo, Instant atTime) {
        return !effectiveFrom.isAfter(atTime) && (effectiveTo == null || effectiveTo.isAfter(atTime));
    }

    private List<DispatchPolicyView> mapDispatchViews(List<DispatchPolicyConfigEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> actorIds = new HashSet<>();
        rows.forEach(r -> {
            if (r.getChangedBy() != null) {
                actorIds.add(r.getChangedBy());
            }
            if (r.getApprovedBy() != null) {
                actorIds.add(r.getApprovedBy());
            }
        });
        Map<UUID, String> names = identityAdminSummaryService.findDisplayNamesByIds(actorIds);
        return rows.stream()
                .map(r -> new DispatchPolicyView(
                        r.getId(),
                        r.getVersion(),
                        deserializeWaves(r.getWavesJson()),
                        r.getMaxRadiusKm(),
                        r.getOfferWindowSeconds(),
                        r.getBatchSize(),
                        r.getOperatingStartLocal(),
                        r.getOperatingEndLocal(),
                        r.getTimezone(),
                        r.getNoTechFallback(),
                        r.isAllowOffersWithoutFreshGps(),
                        r.getEffectiveFrom(),
                        r.getEffectiveTo(),
                        r.getApprovalStatus(),
                        r.isRequiresSecondApprover(),
                        r.getApprovedBy() == null ? null : resolveActorName(r.getApprovedBy(), names),
                        r.getApprovedAt(),
                        r.getChangeReason(),
                        resolveActorName(r.getChangedBy(), names),
                        r.getCreatedAt()))
                .toList();
    }

    private List<WarrantyPolicyView> mapWarrantyViews(List<WarrantyPolicyConfigEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> serviceIds = new HashSet<>();
        Set<UUID> actorIds = new HashSet<>();
        rows.forEach(r -> {
            if (r.getServiceId() != null) {
                serviceIds.add(r.getServiceId());
            }
            if (r.getChangedBy() != null) {
                actorIds.add(r.getChangedBy());
            }
            if (r.getApprovedBy() != null) {
                actorIds.add(r.getApprovedBy());
            }
        });
        Map<UUID, String> serviceNames = catalogueLookupService.findServiceEnglishNames(serviceIds);
        Map<UUID, String> names = identityAdminSummaryService.findDisplayNamesByIds(actorIds);
        return rows.stream()
                .map(r -> new WarrantyPolicyView(
                        r.getId(),
                        r.getServiceId(),
                        r.getServiceId() == null
                                ? "All Services (Default)"
                                : serviceNames.getOrDefault(
                                        r.getServiceId(), r.getServiceId().toString()),
                        r.getVersion(),
                        r.getDurationDays(),
                        r.getClaimWindowDays(),
                        r.getCoveredScope(),
                        r.getExclusions(),
                        r.isPlaceholderText(),
                        r.getEffectiveFrom(),
                        r.getEffectiveTo(),
                        r.getApprovalStatus(),
                        r.isRequiresSecondApprover(),
                        r.getApprovedBy() == null ? null : resolveActorName(r.getApprovedBy(), names),
                        r.getApprovedAt(),
                        r.getChangeReason(),
                        resolveActorName(r.getChangedBy(), names),
                        r.getCreatedAt()))
                .toList();
    }

    private List<WeeklyRemittancePolicyView> mapRemittanceViews(List<WeeklyRemittancePolicyConfigEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> actorIds = new HashSet<>();
        rows.forEach(r -> {
            if (r.getChangedBy() != null) {
                actorIds.add(r.getChangedBy());
            }
            if (r.getApprovedBy() != null) {
                actorIds.add(r.getApprovedBy());
            }
        });
        Map<UUID, String> names = identityAdminSummaryService.findDisplayNamesByIds(actorIds);
        return rows.stream()
                .map(r -> new WeeklyRemittancePolicyView(
                        r.getId(),
                        r.getVersion(),
                        r.getCutoffDay(),
                        r.getStatementDay(),
                        r.getDueDay(),
                        r.getGracePeriodDays(),
                        r.isRequireAdminReviewBeforePause(),
                        r.isExcludeDisputedFromPause(),
                        r.getOfficialUpiIdPlaceholder(),
                        r.getOfficialBankNote(),
                        r.isPlaceholder(),
                        r.getEffectiveFrom(),
                        r.getEffectiveTo(),
                        r.getApprovalStatus(),
                        r.isRequiresSecondApprover(),
                        r.getApprovedBy() == null ? null : resolveActorName(r.getApprovedBy(), names),
                        r.getApprovedAt(),
                        r.getChangeReason(),
                        resolveActorName(r.getChangedBy(), names),
                        r.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrackingPresencePolicyView> listTrackingPresencePolicies() {
        return mapTrackingViews(trackingPolicyRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc());
    }

    @Override
    @Transactional(readOnly = true)
    public TrackingPresencePolicyView resolveTrackingPresencePolicy(Instant atTime) {
        TrackingPresencePolicyConfigEntity resolved =
                trackingPolicyRepository.findByApprovalStatus(OperationalApprovalStatus.APPROVED).stream()
                        .filter(p -> isEffectiveAt(p.getEffectiveFrom(), p.getEffectiveTo(), atTime))
                        .max(Comparator.comparing(TrackingPresencePolicyConfigEntity::getEffectiveFrom)
                                .thenComparingInt(TrackingPresencePolicyConfigEntity::getVersion)
                                .thenComparing(TrackingPresencePolicyConfigEntity::getCreatedAt))
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.NOT_FOUND,
                                "TRACKING_POLICY_NOT_FOUND",
                                "No approved effective tracking and presence policy found at " + atTime));
        return mapTrackingViews(List.of(resolved)).getFirst();
    }

    @Transactional
    public TrackingPresencePolicyView createTrackingPresencePolicy(
            CreateTrackingPresencePolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateEffectiveWindow(request.effectiveFrom(), request.effectiveTo());
        if (request.maxAcceptableAccuracyMeters() < request.degradedAccuracyMeters()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_FAILED",
                    "maxAcceptableAccuracyMeters must be >= degradedAccuracyMeters");
        }
        List<TrackingPresencePolicyConfigEntity> existing =
                trackingPolicyRepository.findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();
        TrackingPresencePolicyConfigEntity previous = existing.stream()
                .max(Comparator.comparingInt(TrackingPresencePolicyConfigEntity::getVersion))
                .orElse(null);
        int nextVersion = previous == null ? 1 : previous.getVersion() + 1;

        Instant now = Instant.now(clock);
        OperationalApprovalStatus status = request.requiresSecondApprover()
                ? OperationalApprovalStatus.PENDING_SECOND_APPROVAL
                : OperationalApprovalStatus.APPROVED;
        UUID approvedBy = status == OperationalApprovalStatus.APPROVED ? principal.userId() : null;
        Instant approvedAt = status == OperationalApprovalStatus.APPROVED ? now : null;

        TrackingPresencePolicyConfigEntity entity = new TrackingPresencePolicyConfigEntity(
                UUID.randomUUID(),
                nextVersion,
                "PORTAL_ONLY",
                request.waitingIntervalSeconds(),
                request.enRouteIntervalSeconds(),
                request.staleThresholdSeconds(),
                request.degradedAccuracyMeters(),
                request.maxAcceptableAccuracyMeters(),
                request.maxTimestampAgeSeconds(),
                request.maxFutureSkewSeconds(),
                request.minUpdateIntervalSeconds(),
                request.minMovementMeters(),
                request.onlineSessionDurationMinutes(),
                request.rawLocationRetentionDays(),
                request.currentAgreementVersion().trim(),
                request.agreementIsPlaceholder(),
                request.effectiveFrom(),
                request.effectiveTo(),
                status,
                request.requiresSecondApprover(),
                approvedBy,
                approvedAt,
                request.changeReason().trim(),
                principal.userId(),
                now);
        trackingPolicyRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TRACKING_POLICY_VERSION_CREATED",
                "TRACKING_PRESENCE_POLICY",
                entity.getId().toString(),
                previous == null ? null : trackingSnapshot(previous),
                trackingSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));

        return mapTrackingViews(List.of(entity)).getFirst();
    }

    @Transactional
    public TrackingPresencePolicyView approveTrackingPresencePolicy(
            UUID policyId, ApproveOperationalPolicyRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        TrackingPresencePolicyConfigEntity entity = trackingPolicyRepository
                .findById(policyId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "TRACKING_POLICY_NOT_FOUND", "Tracking policy not found"));
        ensurePendingAndDistinctApprover(entity.getApprovalStatus(), entity.getChangedBy(), principal.userId());

        Map<String, Object> before = trackingSnapshot(entity);
        entity.approve(principal.userId(), Instant.now(clock));
        trackingPolicyRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TRACKING_POLICY_APPROVED",
                "TRACKING_PRESENCE_POLICY",
                entity.getId().toString(),
                before,
                trackingSnapshot(entity),
                request.approvalNote().trim(),
                sourceIp,
                principal.sessionId()));

        return mapTrackingViews(List.of(entity)).getFirst();
    }

    private List<TrackingPresencePolicyView> mapTrackingViews(List<TrackingPresencePolicyConfigEntity> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<UUID> actorIds = new HashSet<>();
        rows.forEach(r -> {
            if (r.getChangedBy() != null) {
                actorIds.add(r.getChangedBy());
            }
            if (r.getApprovedBy() != null) {
                actorIds.add(r.getApprovedBy());
            }
        });
        Map<UUID, String> names = identityAdminSummaryService.findDisplayNamesByIds(actorIds);
        return rows.stream()
                .map(r -> new TrackingPresencePolicyView(
                        r.getId(),
                        r.getVersion(),
                        r.getTrackingModel(),
                        r.getWaitingIntervalSeconds(),
                        r.getEnRouteIntervalSeconds(),
                        r.getStaleThresholdSeconds(),
                        r.getDegradedAccuracyMeters(),
                        r.getMaxAcceptableAccuracyMeters(),
                        r.getMaxTimestampAgeSeconds(),
                        r.getMaxFutureSkewSeconds(),
                        r.getMinUpdateIntervalSeconds(),
                        r.getMinMovementMeters(),
                        r.getOnlineSessionDurationMinutes(),
                        r.getRawLocationRetentionDays(),
                        r.getCurrentAgreementVersion(),
                        r.isAgreementIsPlaceholder(),
                        r.getEffectiveFrom(),
                        r.getEffectiveTo(),
                        r.getApprovalStatus(),
                        r.isRequiresSecondApprover(),
                        r.getApprovedBy() == null ? null : resolveActorName(r.getApprovedBy(), names),
                        r.getApprovedAt(),
                        r.getChangeReason(),
                        resolveActorName(r.getChangedBy(), names),
                        r.getCreatedAt()))
                .toList();
    }

    private Map<String, Object> trackingSnapshot(TrackingPresencePolicyConfigEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("version", e.getVersion());
        map.put("trackingModel", e.getTrackingModel());
        map.put("waitingIntervalSeconds", e.getWaitingIntervalSeconds());
        map.put("enRouteIntervalSeconds", e.getEnRouteIntervalSeconds());
        map.put("staleThresholdSeconds", e.getStaleThresholdSeconds());
        map.put("onlineSessionDurationMinutes", e.getOnlineSessionDurationMinutes());
        map.put("rawLocationRetentionDays", e.getRawLocationRetentionDays());
        map.put("currentAgreementVersion", e.getCurrentAgreementVersion());
        map.put("effectiveFrom", e.getEffectiveFrom().toString());
        map.put("effectiveTo", e.getEffectiveTo() != null ? e.getEffectiveTo().toString() : null);
        map.put("approvalStatus", e.getApprovalStatus().name());
        return map;
    }

    private String resolveActorName(UUID actorId, Map<UUID, String> names) {
        if (actorId == null) {
            return SYSTEM_SEED_ACTOR;
        }
        return names.getOrDefault(actorId, actorId.toString());
    }

    private Map<String, Object> dispatchSnapshot(DispatchPolicyConfigEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("version", e.getVersion());
        map.put("waves", deserializeWaves(e.getWavesJson()));
        map.put("maxRadiusKm", e.getMaxRadiusKm());
        map.put("offerWindowSeconds", e.getOfferWindowSeconds());
        map.put("batchSize", e.getBatchSize());
        map.put("operatingStartLocal", e.getOperatingStartLocal().toString());
        map.put("operatingEndLocal", e.getOperatingEndLocal().toString());
        map.put("timezone", e.getTimezone());
        map.put("noTechFallback", e.getNoTechFallback());
        map.put("allowOffersWithoutFreshGps", e.isAllowOffersWithoutFreshGps());
        map.put("effectiveFrom", e.getEffectiveFrom().toString());
        map.put("effectiveTo", e.getEffectiveTo() != null ? e.getEffectiveTo().toString() : null);
        map.put("approvalStatus", e.getApprovalStatus().name());
        return map;
    }

    private Map<String, Object> warrantySnapshot(WarrantyPolicyConfigEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("serviceId", e.getServiceId() != null ? e.getServiceId().toString() : null);
        map.put("version", e.getVersion());
        map.put("durationDays", e.getDurationDays());
        map.put("claimWindowDays", e.getClaimWindowDays());
        map.put("placeholderText", e.isPlaceholderText());
        map.put("effectiveFrom", e.getEffectiveFrom().toString());
        map.put("effectiveTo", e.getEffectiveTo() != null ? e.getEffectiveTo().toString() : null);
        map.put("approvalStatus", e.getApprovalStatus().name());
        return map;
    }

    private Map<String, Object> remittanceSnapshot(WeeklyRemittancePolicyConfigEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("version", e.getVersion());
        map.put("cutoffDay", e.getCutoffDay().name());
        map.put("statementDay", e.getStatementDay().name());
        map.put("dueDay", e.getDueDay().name());
        map.put("gracePeriodDays", e.getGracePeriodDays());
        map.put("requireAdminReviewBeforePause", e.isRequireAdminReviewBeforePause());
        map.put("excludeDisputedFromPause", e.isExcludeDisputedFromPause());
        map.put("placeholder", e.isPlaceholder());
        map.put("effectiveFrom", e.getEffectiveFrom().toString());
        map.put("effectiveTo", e.getEffectiveTo() != null ? e.getEffectiveTo().toString() : null);
        map.put("approvalStatus", e.getApprovalStatus().name());
        return map;
    }
}
