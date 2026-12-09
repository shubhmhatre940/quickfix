package com.quickfix.catalogue.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.catalogue.api.LabelEntityType;
import com.quickfix.catalogue.api.TranslationReviewStatus;
import com.quickfix.catalogue.domain.LocalisedLabelEntity;
import com.quickfix.catalogue.domain.ServiceAreaEntity;
import com.quickfix.catalogue.domain.ServiceCategoryEntity;
import com.quickfix.catalogue.domain.ServiceEntity;
import com.quickfix.catalogue.domain.ServiceIssueTypeEntity;
import com.quickfix.catalogue.repository.LocalisedLabelRepository;
import com.quickfix.catalogue.repository.ServiceAreaRepository;
import com.quickfix.catalogue.repository.ServiceCategoryRepository;
import com.quickfix.catalogue.repository.ServiceIssueTypeRepository;
import com.quickfix.catalogue.repository.ServiceRepository;
import com.quickfix.catalogue.web.dto.CatalogueActionResponse;
import com.quickfix.catalogue.web.dto.CategoryResponse;
import com.quickfix.catalogue.web.dto.CreateCategoryRequest;
import com.quickfix.catalogue.web.dto.CreateIssueTypeRequest;
import com.quickfix.catalogue.web.dto.CreateServiceAreaRequest;
import com.quickfix.catalogue.web.dto.CreateServiceRequest;
import com.quickfix.catalogue.web.dto.IssueTypeResponse;
import com.quickfix.catalogue.web.dto.LocalisedLabelInput;
import com.quickfix.catalogue.web.dto.LocalisedLabelResponse;
import com.quickfix.catalogue.web.dto.ServiceAreaResponse;
import com.quickfix.catalogue.web.dto.ServiceResponse;
import com.quickfix.catalogue.web.dto.UpdateCategoryRequest;
import com.quickfix.catalogue.web.dto.UpdateIssueTypeRequest;
import com.quickfix.catalogue.web.dto.UpdateServiceAreaRequest;
import com.quickfix.catalogue.web.dto.UpdateServiceRequest;
import com.quickfix.catalogue.web.dto.UpdateTranslationReviewRequest;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogueService {

    private static final String SYSTEM_SEED_ACTOR = "System Seed";

    private final ServiceCategoryRepository categoryRepository;
    private final ServiceRepository serviceRepository;
    private final ServiceIssueTypeRepository issueTypeRepository;
    private final LocalisedLabelRepository labelRepository;
    private final ServiceAreaRepository areaRepository;
    private final IdentityAdminSummaryService identityAdminSummaryService;
    private final AuditService auditService;
    private final BotCatalogueCache botCatalogueCache;
    private final Clock clock;

    public CatalogueService(
            ServiceCategoryRepository categoryRepository,
            ServiceRepository serviceRepository,
            ServiceIssueTypeRepository issueTypeRepository,
            LocalisedLabelRepository labelRepository,
            ServiceAreaRepository areaRepository,
            IdentityAdminSummaryService identityAdminSummaryService,
            AuditService auditService,
            BotCatalogueCache botCatalogueCache,
            Clock clock) {
        this.categoryRepository = categoryRepository;
        this.serviceRepository = serviceRepository;
        this.issueTypeRepository = issueTypeRepository;
        this.labelRepository = labelRepository;
        this.areaRepository = areaRepository;
        this.identityAdminSummaryService = identityAdminSummaryService;
        this.auditService = auditService;
        this.botCatalogueCache = botCatalogueCache;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        List<ServiceCategoryEntity> categories = categoryRepository.findAllByOrderByDisplayOrderAscSlugAsc();
        if (categories.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = categories.stream().map(ServiceCategoryEntity::getId).toList();
        List<LocalisedLabelEntity> labels =
                labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.CATEGORY, ids);
        Map<UUID, List<LocalisedLabelEntity>> labelsByEntity = groupLabels(labels);

        Set<UUID> actorIds = new HashSet<>();
        categories.forEach(c -> {
            if (c.getUpdatedBy() != null) {
                actorIds.add(c.getUpdatedBy());
            }
        });
        labels.forEach(l -> {
            if (l.getReviewedBy() != null) {
                actorIds.add(l.getReviewedBy());
            }
        });
        Map<UUID, String> userNames = identityAdminSummaryService.findDisplayNamesByIds(actorIds);

        List<CategoryResponse> result = new ArrayList<>();
        for (ServiceCategoryEntity category : categories) {
            result.add(toCategoryResponse(
                    category,
                    serviceRepository.countByCategoryId(category.getId()),
                    labelsByEntity.getOrDefault(category.getId(), List.of()),
                    userNames));
        }
        return result;
    }

    @Transactional
    public CategoryResponse createCategory(
            CreateCategoryRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateLabels(request.labels());
        if (categoryRepository.findBySlug(request.slug()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "CATEGORY_SLUG_EXISTS",
                    "Category slug '" + request.slug() + "' already exists");
        }
        Instant now = Instant.now(clock);
        ServiceCategoryEntity entity = new ServiceCategoryEntity(
                UUID.randomUUID(),
                request.slug().trim(),
                request.displayOrder(),
                request.active(),
                request.iconKey(),
                1,
                principal.userId(),
                now);
        categoryRepository.save(entity);
        List<LocalisedLabelEntity> savedLabels =
                upsertLabels(LabelEntityType.CATEGORY, entity.getId(), request.labels(), principal.userId(), now);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_CATEGORY_CREATED",
                "SERVICE_CATEGORY",
                entity.getId().toString(),
                null,
                categorySnapshot(entity, savedLabels),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        Map<UUID, String> names = Map.of(principal.userId(), principal.displayName());
        return toCategoryResponse(entity, 0L, savedLabels, names);
    }

    @Transactional
    public CategoryResponse updateCategory(
            UUID categoryId, UpdateCategoryRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateLabels(request.labels());
        ServiceCategoryEntity entity = categoryRepository
                .findById(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Category not found"));
        List<LocalisedLabelEntity> beforeLabels =
                labelRepository.findByEntityTypeAndEntityId(LabelEntityType.CATEGORY, categoryId);
        Map<String, Object> beforeState = categorySnapshot(entity, beforeLabels);

        Instant now = Instant.now(clock);
        entity.update(request.displayOrder(), request.active(), request.iconKey(), principal.userId(), now);
        categoryRepository.save(entity);
        List<LocalisedLabelEntity> afterLabels =
                upsertLabels(LabelEntityType.CATEGORY, entity.getId(), request.labels(), principal.userId(), now);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_CATEGORY_UPDATED",
                "SERVICE_CATEGORY",
                entity.getId().toString(),
                beforeState,
                categorySnapshot(entity, afterLabels),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        Map<UUID, String> names = collectLabelActorNames(afterLabels, principal);
        return toCategoryResponse(entity, serviceRepository.countByCategoryId(entity.getId()), afterLabels, names);
    }

    @Transactional
    public CatalogueActionResponse deactivateCategory(
            UUID categoryId, String changeReason, AuthenticatedPrincipal principal, String sourceIp) {
        String reason = requireReason(changeReason, "Admin deactivated service category");
        ServiceCategoryEntity entity = categoryRepository
                .findById(categoryId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Category not found"));
        List<LocalisedLabelEntity> labels =
                labelRepository.findByEntityTypeAndEntityId(LabelEntityType.CATEGORY, categoryId);
        Map<String, Object> beforeState = categorySnapshot(entity, labels);

        Instant now = Instant.now(clock);
        entity.deactivate(principal.userId(), now);
        categoryRepository.save(entity);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_CATEGORY_DEACTIVATED",
                "SERVICE_CATEGORY",
                entity.getId().toString(),
                beforeState,
                categorySnapshot(entity, labels),
                reason,
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        return new CatalogueActionResponse(
                entity.getId(),
                "DEACTIVATED",
                entity.isActive(),
                entity.getVersion(),
                "Category deactivated to preserve catalogue history.");
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> listServices(UUID categoryId) {
        List<ServiceEntity> services = categoryId == null
                ? serviceRepository.findAllByOrderByDisplayOrderAscSlugAsc()
                : serviceRepository.findByCategoryIdOrderByDisplayOrderAscSlugAsc(categoryId);
        if (services.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> categorySlugs = new HashMap<>();
        categoryRepository.findAll().forEach(c -> categorySlugs.put(c.getId(), c.getSlug()));

        List<UUID> serviceIds = services.stream().map(ServiceEntity::getId).toList();
        List<LocalisedLabelEntity> serviceLabels =
                labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.SERVICE, serviceIds);
        Map<UUID, List<LocalisedLabelEntity>> serviceLabelMap = groupLabels(serviceLabels);

        List<ServiceIssueTypeEntity> issues =
                issueTypeRepository.findByServiceIdInOrderByDisplayOrderAscSlugAsc(serviceIds);
        List<UUID> issueIds = issues.stream().map(ServiceIssueTypeEntity::getId).toList();
        List<LocalisedLabelEntity> issueLabels = issueIds.isEmpty()
                ? List.of()
                : labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.ISSUE_TYPE, issueIds);
        Map<UUID, List<LocalisedLabelEntity>> issueLabelMap = groupLabels(issueLabels);

        Set<UUID> actorIds = new HashSet<>();
        services.forEach(s -> {
            if (s.getUpdatedBy() != null) {
                actorIds.add(s.getUpdatedBy());
            }
        });
        issues.forEach(i -> {
            if (i.getUpdatedBy() != null) {
                actorIds.add(i.getUpdatedBy());
            }
        });
        serviceLabels.forEach(l -> {
            if (l.getReviewedBy() != null) {
                actorIds.add(l.getReviewedBy());
            }
        });
        issueLabels.forEach(l -> {
            if (l.getReviewedBy() != null) {
                actorIds.add(l.getReviewedBy());
            }
        });
        Map<UUID, String> userNames = identityAdminSummaryService.findDisplayNamesByIds(actorIds);

        Map<UUID, List<IssueTypeResponse>> issuesByService = new HashMap<>();
        for (ServiceIssueTypeEntity issue : issues) {
            issuesByService
                    .computeIfAbsent(issue.getServiceId(), ignored -> new ArrayList<>())
                    .add(toIssueResponse(issue, issueLabelMap.getOrDefault(issue.getId(), List.of()), userNames));
        }

        List<ServiceResponse> responses = new ArrayList<>();
        for (ServiceEntity service : services) {
            responses.add(toServiceResponse(
                    service,
                    categorySlugs.getOrDefault(service.getCategoryId(), ""),
                    serviceLabelMap.getOrDefault(service.getId(), List.of()),
                    issuesByService.getOrDefault(service.getId(), List.of()),
                    userNames));
        }
        return responses;
    }

    @Transactional
    public ServiceResponse createService(
            CreateServiceRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateLabels(request.labels());
        ServiceCategoryEntity category = categoryRepository
                .findById(request.categoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Category not found"));
        if (serviceRepository.findBySlug(request.slug()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "SERVICE_SLUG_EXISTS", "Service slug '" + request.slug() + "' already exists");
        }
        Instant now = Instant.now(clock);
        ServiceEntity entity = new ServiceEntity(
                UUID.randomUUID(),
                category.getId(),
                request.slug().trim(),
                request.displayOrder(),
                request.active(),
                request.quotePolicy().trim(),
                request.requiredSkill().trim(),
                1,
                principal.userId(),
                now);
        serviceRepository.save(entity);
        List<LocalisedLabelEntity> savedLabels =
                upsertLabels(LabelEntityType.SERVICE, entity.getId(), request.labels(), principal.userId(), now);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_SERVICE_CREATED",
                "SERVICE",
                entity.getId().toString(),
                null,
                serviceSnapshot(entity, savedLabels),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        Map<UUID, String> names = Map.of(principal.userId(), principal.displayName());
        return toServiceResponse(entity, category.getSlug(), savedLabels, List.of(), names);
    }

    @Transactional
    public ServiceResponse updateService(
            UUID serviceId, UpdateServiceRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateLabels(request.labels());
        ServiceEntity entity = serviceRepository
                .findById(serviceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found"));
        ServiceCategoryEntity category = categoryRepository
                .findById(request.categoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "Category not found"));
        List<LocalisedLabelEntity> beforeLabels =
                labelRepository.findByEntityTypeAndEntityId(LabelEntityType.SERVICE, serviceId);
        Map<String, Object> beforeState = serviceSnapshot(entity, beforeLabels);

        Instant now = Instant.now(clock);
        entity.update(
                category.getId(),
                request.displayOrder(),
                request.active(),
                request.quotePolicy().trim(),
                request.requiredSkill().trim(),
                principal.userId(),
                now);
        serviceRepository.save(entity);
        List<LocalisedLabelEntity> afterLabels =
                upsertLabels(LabelEntityType.SERVICE, entity.getId(), request.labels(), principal.userId(), now);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_SERVICE_UPDATED",
                "SERVICE",
                entity.getId().toString(),
                beforeState,
                serviceSnapshot(entity, afterLabels),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        List<ServiceIssueTypeEntity> issues =
                issueTypeRepository.findByServiceIdInOrderByDisplayOrderAscSlugAsc(List.of(entity.getId()));
        List<UUID> issueIds = issues.stream().map(ServiceIssueTypeEntity::getId).toList();
        Map<UUID, List<LocalisedLabelEntity>> issueLabelMap = issueIds.isEmpty()
                ? Collections.emptyMap()
                : groupLabels(labelRepository.findByEntityTypeAndEntityIdIn(LabelEntityType.ISSUE_TYPE, issueIds));
        Map<UUID, String> names = collectLabelActorNames(afterLabels, principal);
        List<IssueTypeResponse> issueResponses = issues.stream()
                .map(i -> toIssueResponse(i, issueLabelMap.getOrDefault(i.getId(), List.of()), names))
                .toList();
        return toServiceResponse(entity, category.getSlug(), afterLabels, issueResponses, names);
    }

    @Transactional
    public CatalogueActionResponse deactivateService(
            UUID serviceId, String changeReason, AuthenticatedPrincipal principal, String sourceIp) {
        String reason = requireReason(changeReason, "Admin deactivated service");
        ServiceEntity entity = serviceRepository
                .findById(serviceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found"));
        List<LocalisedLabelEntity> labels =
                labelRepository.findByEntityTypeAndEntityId(LabelEntityType.SERVICE, serviceId);
        Map<String, Object> beforeState = serviceSnapshot(entity, labels);

        Instant now = Instant.now(clock);
        entity.deactivate(principal.userId(), now);
        serviceRepository.save(entity);

        String action = entity.isReferencedByHistory()
                ? "CATALOG_SERVICE_DEACTIVATED_HISTORY_PROTECTED"
                : "CATALOG_SERVICE_DEACTIVATED";
        String message = entity.isReferencedByHistory()
                ? "Service is referenced by historical records and cannot be hard-deleted; deactivated instead."
                : "Service deactivated to preserve audit and pricing history.";

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                action,
                "SERVICE",
                entity.getId().toString(),
                beforeState,
                serviceSnapshot(entity, labels),
                reason,
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        return new CatalogueActionResponse(
                entity.getId(), "DEACTIVATED", entity.isActive(), entity.getVersion(), message);
    }

    @Transactional
    public IssueTypeResponse createIssueType(
            UUID serviceId, CreateIssueTypeRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateLabels(request.labels());
        if (!serviceRepository.existsById(serviceId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found");
        }
        if (issueTypeRepository.findBySlug(request.slug()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "ISSUE_SLUG_EXISTS", "Issue slug '" + request.slug() + "' already exists");
        }
        Instant now = Instant.now(clock);
        ServiceIssueTypeEntity entity = new ServiceIssueTypeEntity(
                UUID.randomUUID(),
                serviceId,
                request.slug().trim(),
                request.displayOrder(),
                request.active(),
                1,
                principal.userId(),
                now);
        issueTypeRepository.save(entity);
        List<LocalisedLabelEntity> savedLabels =
                upsertLabels(LabelEntityType.ISSUE_TYPE, entity.getId(), request.labels(), principal.userId(), now);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_ISSUE_CREATED",
                "SERVICE_ISSUE_TYPE",
                entity.getId().toString(),
                null,
                issueSnapshot(entity, savedLabels),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        Map<UUID, String> names = Map.of(principal.userId(), principal.displayName());
        return toIssueResponse(entity, savedLabels, names);
    }

    @Transactional
    public IssueTypeResponse updateIssueType(
            UUID issueId, UpdateIssueTypeRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateLabels(request.labels());
        ServiceIssueTypeEntity entity = issueTypeRepository
                .findById(issueId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ISSUE_NOT_FOUND", "Issue type not found"));
        List<LocalisedLabelEntity> beforeLabels =
                labelRepository.findByEntityTypeAndEntityId(LabelEntityType.ISSUE_TYPE, issueId);
        Map<String, Object> beforeState = issueSnapshot(entity, beforeLabels);

        Instant now = Instant.now(clock);
        entity.update(request.displayOrder(), request.active(), principal.userId(), now);
        issueTypeRepository.save(entity);
        List<LocalisedLabelEntity> afterLabels =
                upsertLabels(LabelEntityType.ISSUE_TYPE, entity.getId(), request.labels(), principal.userId(), now);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_ISSUE_UPDATED",
                "SERVICE_ISSUE_TYPE",
                entity.getId().toString(),
                beforeState,
                issueSnapshot(entity, afterLabels),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        Map<UUID, String> names = collectLabelActorNames(afterLabels, principal);
        return toIssueResponse(entity, afterLabels, names);
    }

    @Transactional
    public LocalisedLabelResponse updateTranslationReviewStatus(
            UUID labelId, UpdateTranslationReviewRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        LocalisedLabelEntity label = labelRepository
                .findById(labelId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LABEL_NOT_FOUND", "Label not found"));

        Map<String, Object> beforeState = labelSnapshot(label);
        Instant now = Instant.now(clock);
        label.updateReviewStatus(request.reviewStatus(), principal.userId(), now);
        labelRepository.save(label);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "CATALOG_TRANSLATION_REVIEW_UPDATED",
                "LOCALISED_LABEL",
                label.getId().toString(),
                beforeState,
                labelSnapshot(label),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        Map<UUID, String> names = Map.of(principal.userId(), principal.displayName());
        return toLabelResponse(label, names);
    }

    @Transactional(readOnly = true)
    public List<ServiceAreaResponse> listServiceAreas() {
        List<ServiceAreaEntity> areas = areaRepository.findAllByOrderByNameAsc();
        if (areas.isEmpty()) {
            return List.of();
        }
        Map<UUID, ServiceAreaRepository.AreaCentroidProjection> centroids = new HashMap<>();
        areaRepository.findAllCentroids().forEach(c -> centroids.put(c.getId(), c));

        Set<UUID> actorIds = new HashSet<>();
        areas.forEach(a -> {
            if (a.getUpdatedBy() != null) {
                actorIds.add(a.getUpdatedBy());
            }
        });
        Map<UUID, String> names = identityAdminSummaryService.findDisplayNamesByIds(actorIds);

        return areas.stream()
                .map(a -> toAreaResponse(a, centroids.get(a.getId()), names))
                .toList();
    }

    @Transactional
    public ServiceAreaResponse createServiceArea(
            CreateServiceAreaRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateTimezone(request.timezone());
        validateCoordinates(request.centroidLat(), request.centroidLng());
        if (areaRepository.findByCode(request.code()).isPresent()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "AREA_CODE_EXISTS",
                    "Service area code '" + request.code() + "' already exists");
        }
        Instant now = Instant.now(clock);
        ServiceAreaEntity entity = new ServiceAreaEntity(
                UUID.randomUUID(),
                request.code().trim(),
                request.name().trim(),
                request.locality().trim(),
                request.city().trim(),
                request.state().trim(),
                request.pincode().trim(),
                request.timezone().trim(),
                request.active(),
                1,
                principal.userId(),
                now);
        areaRepository.save(entity);
        if (request.centroidLat() != null && request.centroidLng() != null) {
            areaRepository.updateCentroid(entity.getId(), request.centroidLng(), request.centroidLat());
        }

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "SERVICE_AREA_CREATED",
                "SERVICE_AREA",
                entity.getId().toString(),
                null,
                areaSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        return new ServiceAreaResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getLocality(),
                entity.getCity(),
                entity.getState(),
                entity.getPincode(),
                entity.getTimezone(),
                request.centroidLat(),
                request.centroidLng(),
                entity.isActive(),
                entity.getVersion(),
                principal.displayName(),
                entity.getUpdatedAt());
    }

    @Transactional
    public ServiceAreaResponse updateServiceArea(
            UUID areaId, UpdateServiceAreaRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        validateTimezone(request.timezone());
        validateCoordinates(request.centroidLat(), request.centroidLng());
        ServiceAreaEntity entity = areaRepository
                .findById(areaId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "AREA_NOT_FOUND", "Service area not found"));
        Map<String, Object> beforeState = areaSnapshot(entity);

        Instant now = Instant.now(clock);
        entity.update(
                request.name().trim(),
                request.locality().trim(),
                request.city().trim(),
                request.state().trim(),
                request.pincode().trim(),
                request.timezone().trim(),
                request.active(),
                principal.userId(),
                now);
        areaRepository.save(entity);
        if (request.centroidLat() != null && request.centroidLng() != null) {
            areaRepository.updateCentroid(entity.getId(), request.centroidLng(), request.centroidLat());
        }

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "SERVICE_AREA_UPDATED",
                "SERVICE_AREA",
                entity.getId().toString(),
                beforeState,
                areaSnapshot(entity),
                request.changeReason().trim(),
                sourceIp,
                principal.sessionId()));
        botCatalogueCache.invalidateAll();

        Double lat = request.centroidLat();
        Double lng = request.centroidLng();
        if (lat == null || lng == null) {
            for (ServiceAreaRepository.AreaCentroidProjection c : areaRepository.findAllCentroids()) {
                if (c.getId().equals(entity.getId())) {
                    lat = c.getLatitude();
                    lng = c.getLongitude();
                    break;
                }
            }
        }
        return new ServiceAreaResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getLocality(),
                entity.getCity(),
                entity.getState(),
                entity.getPincode(),
                entity.getTimezone(),
                lat,
                lng,
                entity.isActive(),
                entity.getVersion(),
                principal.displayName(),
                entity.getUpdatedAt());
    }

    private List<LocalisedLabelEntity> upsertLabels(
            LabelEntityType entityType, UUID entityId, List<LocalisedLabelInput> inputs, UUID actorId, Instant now) {
        List<LocalisedLabelEntity> result = new ArrayList<>();
        for (LocalisedLabelInput input : inputs) {
            TranslationReviewStatus reviewStatus = input.translationReviewStatus() != null
                    ? input.translationReviewStatus()
                    : ("en".equals(input.languageCode())
                            ? TranslationReviewStatus.REVIEWED
                            : TranslationReviewStatus.NEEDS_REVIEW);
            LocalisedLabelEntity label = labelRepository
                    .findByEntityTypeAndEntityIdAndLanguageCode(entityType, entityId, input.languageCode())
                    .map(existing -> {
                        existing.updateText(input.labelText().trim(), input.description(), reviewStatus, actorId, now);
                        return existing;
                    })
                    .orElseGet(() -> new LocalisedLabelEntity(
                            UUID.randomUUID(),
                            entityType,
                            entityId,
                            input.languageCode(),
                            input.labelText().trim(),
                            input.description(),
                            reviewStatus,
                            actorId,
                            now));
            result.add(labelRepository.save(label));
        }
        result.sort(Comparator.comparing(LocalisedLabelEntity::getLanguageCode));
        return result;
    }

    private void validateLabels(List<LocalisedLabelInput> labels) {
        Set<String> seen = new HashSet<>();
        boolean hasEnglish = false;
        for (LocalisedLabelInput input : labels) {
            if (!seen.add(input.languageCode())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_FAILED",
                        "Duplicate language code '" + input.languageCode() + "' in labels");
            }
            if ("en".equals(input.languageCode())) {
                hasEnglish = true;
            }
        }
        if (!hasEnglish) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "An English ('en') label is required");
        }
    }

    private void validateTimezone(String timezone) {
        try {
            ZoneId.of(timezone.trim());
        } catch (DateTimeException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Invalid IANA timezone: " + timezone);
        }
    }

    private void validateCoordinates(Double lat, Double lng) {
        if ((lat == null) != (lng == null)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_FAILED",
                    "Both centroidLat and centroidLng must be provided together");
        }
        if (lat != null && (lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Centroid latitude/longitude out of range");
        }
    }

    private String requireReason(String reason, String fallback) {
        if (reason == null || reason.isBlank()) {
            return fallback;
        }
        String trimmed = reason.trim();
        if (trimmed.length() < 3) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Change reason must be at least 3 characters");
        }
        return trimmed;
    }

    private Map<UUID, List<LocalisedLabelEntity>> groupLabels(List<LocalisedLabelEntity> labels) {
        Map<UUID, List<LocalisedLabelEntity>> grouped = new HashMap<>();
        for (LocalisedLabelEntity label : labels) {
            grouped.computeIfAbsent(label.getEntityId(), ignored -> new ArrayList<>())
                    .add(label);
        }
        grouped.values().forEach(list -> list.sort(Comparator.comparing(LocalisedLabelEntity::getLanguageCode)));
        return grouped;
    }

    private Map<UUID, String> collectLabelActorNames(
            List<LocalisedLabelEntity> labels, AuthenticatedPrincipal principal) {
        Set<UUID> ids = new HashSet<>();
        ids.add(principal.userId());
        labels.forEach(l -> {
            if (l.getReviewedBy() != null) {
                ids.add(l.getReviewedBy());
            }
        });
        Map<UUID, String> names = new HashMap<>(identityAdminSummaryService.findDisplayNamesByIds(ids));
        names.putIfAbsent(principal.userId(), principal.displayName());
        return names;
    }

    private CategoryResponse toCategoryResponse(
            ServiceCategoryEntity category,
            long serviceCount,
            List<LocalisedLabelEntity> labels,
            Map<UUID, String> userNames) {
        return new CategoryResponse(
                category.getId(),
                category.getSlug(),
                category.getDisplayOrder(),
                category.isActive(),
                category.getIconKey(),
                category.getVersion(),
                resolveActorName(category.getUpdatedBy(), userNames),
                category.getUpdatedAt(),
                serviceCount,
                labels.stream().map(l -> toLabelResponse(l, userNames)).toList());
    }

    private ServiceResponse toServiceResponse(
            ServiceEntity service,
            String categorySlug,
            List<LocalisedLabelEntity> labels,
            List<IssueTypeResponse> issues,
            Map<UUID, String> userNames) {
        return new ServiceResponse(
                service.getId(),
                service.getCategoryId(),
                categorySlug,
                service.getSlug(),
                service.getDisplayOrder(),
                service.isActive(),
                service.getQuotePolicy(),
                service.getRequiredSkill(),
                service.isReferencedByHistory(),
                service.getVersion(),
                resolveActorName(service.getUpdatedBy(), userNames),
                service.getUpdatedAt(),
                labels.stream().map(l -> toLabelResponse(l, userNames)).toList(),
                issues);
    }

    private IssueTypeResponse toIssueResponse(
            ServiceIssueTypeEntity issue, List<LocalisedLabelEntity> labels, Map<UUID, String> userNames) {
        return new IssueTypeResponse(
                issue.getId(),
                issue.getServiceId(),
                issue.getSlug(),
                issue.getDisplayOrder(),
                issue.isActive(),
                issue.getVersion(),
                resolveActorName(issue.getUpdatedBy(), userNames),
                issue.getUpdatedAt(),
                labels.stream().map(l -> toLabelResponse(l, userNames)).toList());
    }

    private LocalisedLabelResponse toLabelResponse(LocalisedLabelEntity label, Map<UUID, String> userNames) {
        return new LocalisedLabelResponse(
                label.getId(),
                label.getLanguageCode(),
                label.getLabelText(),
                label.getDescription(),
                label.getTranslationReviewStatus(),
                label.getReviewedBy() == null ? null : resolveActorName(label.getReviewedBy(), userNames),
                label.getReviewedAt(),
                label.getUpdatedAt());
    }

    private ServiceAreaResponse toAreaResponse(
            ServiceAreaEntity area,
            ServiceAreaRepository.AreaCentroidProjection centroid,
            Map<UUID, String> userNames) {
        return new ServiceAreaResponse(
                area.getId(),
                area.getCode(),
                area.getName(),
                area.getLocality(),
                area.getCity(),
                area.getState(),
                area.getPincode(),
                area.getTimezone(),
                centroid != null ? centroid.getLatitude() : null,
                centroid != null ? centroid.getLongitude() : null,
                area.isActive(),
                area.getVersion(),
                resolveActorName(area.getUpdatedBy(), userNames),
                area.getUpdatedAt());
    }

    private String resolveActorName(UUID actorId, Map<UUID, String> userNames) {
        if (actorId == null) {
            return SYSTEM_SEED_ACTOR;
        }
        return userNames.getOrDefault(actorId, actorId.toString());
    }

    private Map<String, Object> categorySnapshot(ServiceCategoryEntity entity, List<LocalisedLabelEntity> labels) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("slug", entity.getSlug());
        map.put("displayOrder", entity.getDisplayOrder());
        map.put("active", entity.isActive());
        map.put("iconKey", entity.getIconKey());
        map.put("version", entity.getVersion());
        map.put("labels", labelsToAuditMap(labels));
        return map;
    }

    private Map<String, Object> serviceSnapshot(ServiceEntity entity, List<LocalisedLabelEntity> labels) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("categoryId", entity.getCategoryId().toString());
        map.put("slug", entity.getSlug());
        map.put("displayOrder", entity.getDisplayOrder());
        map.put("active", entity.isActive());
        map.put("quotePolicy", entity.getQuotePolicy());
        map.put("requiredSkill", entity.getRequiredSkill());
        map.put("referencedByHistory", entity.isReferencedByHistory());
        map.put("version", entity.getVersion());
        map.put("labels", labelsToAuditMap(labels));
        return map;
    }

    private Map<String, Object> issueSnapshot(ServiceIssueTypeEntity entity, List<LocalisedLabelEntity> labels) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("serviceId", entity.getServiceId().toString());
        map.put("slug", entity.getSlug());
        map.put("displayOrder", entity.getDisplayOrder());
        map.put("active", entity.isActive());
        map.put("version", entity.getVersion());
        map.put("labels", labelsToAuditMap(labels));
        return map;
    }

    private Map<String, Object> labelSnapshot(LocalisedLabelEntity label) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("entityType", label.getEntityType().name());
        map.put("entityId", label.getEntityId().toString());
        map.put("languageCode", label.getLanguageCode());
        map.put("labelText", label.getLabelText());
        map.put("translationReviewStatus", label.getTranslationReviewStatus().name());
        return map;
    }

    private Map<String, Object> areaSnapshot(ServiceAreaEntity area) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", area.getCode());
        map.put("name", area.getName());
        map.put("locality", area.getLocality());
        map.put("city", area.getCity());
        map.put("state", area.getState());
        map.put("pincode", area.getPincode());
        map.put("timezone", area.getTimezone());
        map.put("active", area.isActive());
        map.put("version", area.getVersion());
        return map;
    }

    private Map<String, Object> labelsToAuditMap(List<LocalisedLabelEntity> labels) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (LocalisedLabelEntity label : labels) {
            result.put(
                    label.getLanguageCode(),
                    Map.of(
                            "text", label.getLabelText(),
                            "reviewStatus", label.getTranslationReviewStatus().name()));
        }
        return result;
    }
}
