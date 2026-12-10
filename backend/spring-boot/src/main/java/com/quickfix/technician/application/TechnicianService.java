package com.quickfix.technician.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.identity.api.TechnicianIdentityDto;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.events.TechnicianStatusChangedEvent;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.shared.storage.PrivateObjectStorage;
import com.quickfix.shared.storage.StoredObjectRef;
import com.quickfix.technician.api.DocumentReviewStatus;
import com.quickfix.technician.api.DocumentType;
import com.quickfix.technician.api.TechnicianEligibilityDto;
import com.quickfix.technician.api.TechnicianEligibilityService;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import com.quickfix.technician.domain.TechnicianDocumentEntity;
import com.quickfix.technician.domain.TechnicianEntity;
import com.quickfix.technician.domain.TechnicianServiceAreaEntity;
import com.quickfix.technician.domain.TechnicianSkillEntity;
import com.quickfix.technician.domain.TechnicianSupportTicketEntity;
import com.quickfix.technician.domain.TechnicianTermsAcceptanceEntity;
import com.quickfix.technician.repository.TechnicianDocumentRepository;
import com.quickfix.technician.repository.TechnicianRepository;
import com.quickfix.technician.repository.TechnicianServiceAreaRepository;
import com.quickfix.technician.repository.TechnicianSkillRepository;
import com.quickfix.technician.repository.TechnicianSupportTicketRepository;
import com.quickfix.technician.repository.TechnicianTermsAcceptanceRepository;
import com.quickfix.technician.web.dto.AcceptTermsRequest;
import com.quickfix.technician.web.dto.AdminTechnicianSummaryResponse;
import com.quickfix.technician.web.dto.CreateSupportTicketRequest;
import com.quickfix.technician.web.dto.CreateTechnicianAccountRequest;
import com.quickfix.technician.web.dto.DownloadedDocument;
import com.quickfix.technician.web.dto.ReviewDocumentRequest;
import com.quickfix.technician.web.dto.SupportTicketResponse;
import com.quickfix.technician.web.dto.TechnicianAreaInput;
import com.quickfix.technician.web.dto.TechnicianAreaResponse;
import com.quickfix.technician.web.dto.TechnicianCatalogOptionsResponse;
import com.quickfix.technician.web.dto.TechnicianDocumentResponse;
import com.quickfix.technician.web.dto.TechnicianProfileResponse;
import com.quickfix.technician.web.dto.TechnicianSkillInput;
import com.quickfix.technician.web.dto.TechnicianSkillResponse;
import com.quickfix.technician.web.dto.TermsAcceptanceResponse;
import com.quickfix.technician.web.dto.UpdateTechnicianProfileRequest;
import com.quickfix.technician.web.dto.UpdateTechnicianVerificationRequest;
import com.quickfix.technician.web.dto.VerifySkillRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TechnicianService implements TechnicianEligibilityService {

    private final TechnicianRepository technicianRepository;
    private final TechnicianSkillRepository skillRepository;
    private final TechnicianServiceAreaRepository areaRepository;
    private final TechnicianTermsAcceptanceRepository termsRepository;
    private final TechnicianDocumentRepository documentRepository;
    private final TechnicianSupportTicketRepository supportTicketRepository;
    private final IdentityAdminSummaryService identityService;
    private final CatalogueLookupService catalogueLookupService;
    private final OperationalPolicyLookupService operationalPolicyLookupService;
    private final PrivateObjectStorage privateObjectStorage;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public TechnicianService(
            TechnicianRepository technicianRepository,
            TechnicianSkillRepository skillRepository,
            TechnicianServiceAreaRepository areaRepository,
            TechnicianTermsAcceptanceRepository termsRepository,
            TechnicianDocumentRepository documentRepository,
            TechnicianSupportTicketRepository supportTicketRepository,
            IdentityAdminSummaryService identityService,
            CatalogueLookupService catalogueLookupService,
            OperationalPolicyLookupService operationalPolicyLookupService,
            PrivateObjectStorage privateObjectStorage,
            AuditService auditService,
            ApplicationEventPublisher eventPublisher,
            Clock clock) {
        this.technicianRepository = technicianRepository;
        this.skillRepository = skillRepository;
        this.areaRepository = areaRepository;
        this.termsRepository = termsRepository;
        this.documentRepository = documentRepository;
        this.supportTicketRepository = supportTicketRepository;
        this.identityService = identityService;
        this.catalogueLookupService = catalogueLookupService;
        this.operationalPolicyLookupService = operationalPolicyLookupService;
        this.privateObjectStorage = privateObjectStorage;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public TechnicianEligibilityDto getEligibility(UUID technicianId) {
        TechnicianEntity tech = getOrCreateTechnician(technicianId);
        TrackingPresencePolicyView policy = resolveCurrentTrackingPolicy();
        List<TechnicianSkillEntity> skills = skillRepository.findByTechnicianIdOrderByCreatedAtAsc(technicianId);
        List<TechnicianServiceAreaEntity> areas = areaRepository.findByTechnicianIdOrderByPriorityAsc(technicianId);
        return evaluateEligibility(tech, policy, skills, areas);
    }

    @Transactional
    public TechnicianProfileResponse getOwnProfile(UUID technicianId) {
        TechnicianIdentityDto identity = requireTechnicianIdentity(technicianId);
        TechnicianEntity tech = getOrCreateTechnician(technicianId);
        return buildProfileResponse(identity, tech);
    }

    @Transactional
    public TechnicianProfileResponse updateOwnProfile(
            UUID technicianId,
            UpdateTechnicianProfileRequest request,
            AuthenticatedPrincipal principal,
            String sourceIp) {
        TechnicianIdentityDto identity = requireTechnicianIdentity(technicianId);
        TechnicianEntity tech = getOrCreateTechnician(technicianId);
        Instant now = Instant.now(clock);

        Map<String, Object> before = technicianSnapshot(tech);
        identityService.updateTechnicianDisplayName(technicianId, request.displayName());
        tech.updateProfile(
                request.experienceYears(),
                request.bio() != null ? request.bio().trim() : null,
                request.preferredLanguage(),
                request.spokenLanguages().trim(),
                request.emergencyContactName() != null
                        ? request.emergencyContactName().trim()
                        : null,
                request.emergencyContactPhone() != null
                                && !request.emergencyContactPhone().isBlank()
                        ? request.emergencyContactPhone().trim()
                        : null,
                now);
        technicianRepository.save(tech);

        if (request.skills() != null) {
            syncSkills(technicianId, request.skills(), now);
        }
        if (request.serviceAreas() != null) {
            syncAreas(technicianId, request.serviceAreas(), now);
        }

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_PROFILE_UPDATED",
                "TECHNICIAN",
                technicianId.toString(),
                before,
                technicianSnapshot(tech),
                "Technician updated profile, skills, or service areas",
                sourceIp,
                principal.sessionId()));

        TechnicianIdentityDto refreshedIdentity = requireTechnicianIdentity(technicianId);
        return buildProfileResponse(refreshedIdentity, tech);
    }

    @Transactional
    public TermsAcceptanceResponse acceptTerms(
            UUID technicianId,
            AcceptTermsRequest request,
            AuthenticatedPrincipal principal,
            String sourceIp,
            String userAgent) {
        requireTechnicianIdentity(technicianId);
        TechnicianEntity tech = getOrCreateTechnician(technicianId);
        TrackingPresencePolicyView policy = resolveCurrentTrackingPolicy();
        String version = request.agreementVersion().trim();
        if (!policy.currentAgreementVersion().equals(version)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "OUTDATED_AGREEMENT_VERSION",
                    "Please accept the current agreement version: " + policy.currentAgreementVersion());
        }

        Instant now = Instant.now(clock);
        TechnicianTermsAcceptanceEntity saved = termsRepository
                .findByTechnicianIdAndAgreementVersion(technicianId, version)
                .orElseGet(() -> termsRepository.save(new TechnicianTermsAcceptanceEntity(
                        UUID.randomUUID(),
                        technicianId,
                        version,
                        policy.agreementIsPlaceholder(),
                        now,
                        sourceIp,
                        truncateUserAgent(userAgent))));
        tech.recordAgreementAccepted(version, saved.getAcceptedAt());
        technicianRepository.save(tech);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_TERMS_ACCEPTED",
                "TECHNICIAN_TERMS",
                saved.getId().toString(),
                null,
                Map.of(
                        "agreementVersion", saved.getAgreementVersion(),
                        "placeholder", saved.isPlaceholderAgreement()),
                "Technician accepted versioned platform terms",
                sourceIp,
                principal.sessionId()));

        return new TermsAcceptanceResponse(
                saved.getId(), saved.getAgreementVersion(), saved.isPlaceholderAgreement(), saved.getAcceptedAt());
    }

    @Transactional
    public TechnicianDocumentResponse uploadDocument(
            UUID technicianId,
            DocumentType documentType,
            String originalFilename,
            String contentType,
            byte[] fileBytes,
            AuthenticatedPrincipal principal,
            String sourceIp) {
        requireTechnicianIdentity(technicianId);
        getOrCreateTechnician(technicianId);

        StoredObjectRef stored = privateObjectStorage.store("tech-docs", contentType, fileBytes);
        String safeFilename = sanitizeFilename(originalFilename);
        Instant now = Instant.now(clock);
        TechnicianDocumentEntity doc = new TechnicianDocumentEntity(
                UUID.randomUUID(),
                technicianId,
                documentType,
                stored.storageKey(),
                safeFilename,
                contentType.toLowerCase(),
                stored.sizeBytes(),
                stored.sha256Checksum(),
                true,
                now);
        documentRepository.save(doc);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_DOCUMENT_UPLOADED",
                "TECHNICIAN_DOCUMENT",
                doc.getId().toString(),
                null,
                Map.of(
                        "documentType", doc.getDocumentType().name(),
                        "contentType", doc.getContentType(),
                        "sizeBytes", doc.getSizeBytes()),
                "Technician uploaded private verification document",
                sourceIp,
                principal.sessionId()));

        return toDocumentResponse(doc, Map.of());
    }

    @Transactional(readOnly = true)
    public List<TechnicianDocumentResponse> listOwnDocuments(UUID technicianId) {
        List<TechnicianDocumentEntity> docs = documentRepository.findByTechnicianIdOrderByUploadedAtDesc(technicianId);
        return mapDocumentResponses(docs);
    }

    @Transactional(readOnly = true)
    public TechnicianCatalogOptionsResponse getCatalogOptions() {
        return new TechnicianCatalogOptionsResponse(
                catalogueLookupService.listActiveServices(), catalogueLookupService.listActiveAreas());
    }

    @Transactional
    public SupportTicketResponse submitSupportTicket(
            UUID technicianId, CreateSupportTicketRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        requireTechnicianIdentity(technicianId);
        getOrCreateTechnician(technicianId);
        Instant now = Instant.now(clock);
        TechnicianSupportTicketEntity ticket = new TechnicianSupportTicketEntity(
                UUID.randomUUID(),
                technicianId,
                request.category(),
                request.description().trim(),
                now);
        supportTicketRepository.save(ticket);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_SUPPORT_REPORT_CREATED",
                "SUPPORT_TICKET",
                ticket.getId().toString(),
                null,
                Map.of("category", ticket.getCategory().name(), "status", ticket.getStatus()),
                "Technician submitted portal support ticket",
                sourceIp,
                principal.sessionId()));

        return new SupportTicketResponse(
                ticket.getId(),
                ticket.getCategory(),
                ticket.getDescription(),
                ticket.getStatus(),
                ticket.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<SupportTicketResponse> listOwnSupportTickets(UUID technicianId) {
        return supportTicketRepository.findByTechnicianIdOrderByCreatedAtDesc(technicianId).stream()
                .map(t -> new SupportTicketResponse(
                        t.getId(), t.getCategory(), t.getDescription(), t.getStatus(), t.getCreatedAt()))
                .toList();
    }

    // -------------------------------------------------------------------------
    // Admin Review & Onboarding Workflows
    // -------------------------------------------------------------------------

    @Transactional
    public List<AdminTechnicianSummaryResponse> listTechniciansForAdmin(TechnicianVerificationStatus statusFilter) {
        List<TechnicianIdentityDto> identities = identityService.listTechnicianIdentities();
        if (identities.isEmpty()) {
            return List.of();
        }
        Instant now = Instant.now(clock);
        Map<UUID, TechnicianEntity> techById = new HashMap<>();
        for (TechnicianEntity entity : technicianRepository.findAll()) {
            techById.put(entity.getUserId(), entity);
        }
        // Ensure every registered TECHNICIAN user has a TechnicianEntity profile row
        for (TechnicianIdentityDto id : identities) {
            techById.computeIfAbsent(id.userId(), uid -> technicianRepository.save(new TechnicianEntity(uid, now)));
        }

        List<TechnicianIdentityDto> filtered = identities.stream()
                .filter(id -> statusFilter == null || techById.get(id.userId()).getVerificationStatus() == statusFilter)
                .toList();
        if (filtered.isEmpty()) {
            return List.of();
        }

        List<UUID> techIds =
                filtered.stream().map(TechnicianIdentityDto::userId).toList();
        Map<UUID, List<TechnicianSkillEntity>> skillsByTech = skillRepository.findByTechnicianIdIn(techIds).stream()
                .collect(Collectors.groupingBy(TechnicianSkillEntity::getTechnicianId));
        Map<UUID, List<TechnicianServiceAreaEntity>> areasByTech = areaRepository.findByTechnicianIdIn(techIds).stream()
                .collect(Collectors.groupingBy(TechnicianServiceAreaEntity::getTechnicianId));
        Map<UUID, List<TechnicianDocumentEntity>> docsByTech = documentRepository.findByTechnicianIdIn(techIds).stream()
                .collect(Collectors.groupingBy(TechnicianDocumentEntity::getTechnicianId));

        Set<UUID> adminIds = new HashSet<>();
        filtered.forEach(id -> {
            UUID verifier = techById.get(id.userId()).getVerifiedBy();
            if (verifier != null) {
                adminIds.add(verifier);
            }
        });
        Map<UUID, String> adminNames = identityService.findDisplayNamesByIds(adminIds);
        TrackingPresencePolicyView policy = resolveCurrentTrackingPolicy();

        List<AdminTechnicianSummaryResponse> summaries = new ArrayList<>();
        for (TechnicianIdentityDto identity : filtered) {
            TechnicianEntity tech = techById.get(identity.userId());
            List<TechnicianSkillEntity> skills = skillsByTech.getOrDefault(identity.userId(), List.of());
            List<TechnicianServiceAreaEntity> areas = areasByTech.getOrDefault(identity.userId(), List.of());
            List<TechnicianDocumentEntity> docs = docsByTech.getOrDefault(identity.userId(), List.of());
            int verifiedSkills = (int)
                    skills.stream().filter(TechnicianSkillEntity::isVerified).count();
            int pendingDocs = (int) docs.stream()
                    .filter(d -> d.getReviewStatus() == DocumentReviewStatus.PENDING)
                    .count();
            boolean termsAccepted = policy.currentAgreementVersion().equals(tech.getAgreementVersion());

            summaries.add(new AdminTechnicianSummaryResponse(
                    identity.userId(),
                    identity.phoneE164(),
                    identity.displayName(),
                    identity.accountStatus(),
                    tech.getVerificationStatus(),
                    tech.isActiveStatus(),
                    tech.getExperienceYears(),
                    tech.getAgreementVersion(),
                    termsAccepted,
                    skills.size(),
                    verifiedSkills,
                    (int) areas.stream()
                            .filter(TechnicianServiceAreaEntity::isActive)
                            .count(),
                    docs.size(),
                    pendingDocs,
                    tech.getVerifiedBy() == null ? null : adminNames.get(tech.getVerifiedBy()),
                    tech.getVerifiedAt(),
                    tech.getCreatedAt()));
        }
        return summaries;
    }

    @Transactional
    public TechnicianProfileResponse getTechnicianDetailForAdmin(UUID technicianId) {
        TechnicianIdentityDto identity = requireTechnicianIdentity(technicianId);
        TechnicianEntity tech = getOrCreateTechnician(technicianId);
        return buildProfileResponse(identity, tech);
    }

    @Transactional
    public TechnicianProfileResponse createTechnicianAccountByAdmin(
            CreateTechnicianAccountRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        TechnicianIdentityDto identity = identityService.createTechnicianAccount(
                request.phoneE164(), request.displayName(), request.initialPassword());
        Instant now = Instant.now(clock);
        TechnicianEntity tech = technicianRepository.save(new TechnicianEntity(identity.userId(), now));

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "ADMIN_TECHNICIAN_CREATED",
                "TECHNICIAN",
                identity.userId().toString(),
                null,
                technicianSnapshot(tech),
                request.reason().trim(),
                sourceIp,
                principal.sessionId()));

        return buildProfileResponse(identity, tech);
    }

    @Transactional
    public TechnicianProfileResponse updateVerificationStatus(
            UUID technicianId,
            UpdateTechnicianVerificationRequest request,
            AuthenticatedPrincipal principal,
            String sourceIp) {
        requireTechnicianIdentity(technicianId);
        TechnicianEntity tech = getOrCreateTechnician(technicianId);
        Map<String, Object> before = technicianSnapshot(tech);

        Instant now = Instant.now(clock);
        boolean effectiveActive =
                request.verificationStatus() == TechnicianVerificationStatus.APPROVED && request.activeStatus();
        tech.updateVerification(
                request.verificationStatus(), effectiveActive, request.reason().trim(), principal.userId(), now);
        technicianRepository.save(tech);

        if (request.verificationStatus() == TechnicianVerificationStatus.SUSPENDED) {
            identityService.updateTechnicianAccountStatus(technicianId, "SUSPENDED");
        } else if (request.verificationStatus() == TechnicianVerificationStatus.APPROVED
                || request.verificationStatus() == TechnicianVerificationStatus.PENDING) {
            identityService.updateTechnicianAccountStatus(technicianId, "ACTIVE");
        }

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_VERIFICATION_UPDATED",
                "TECHNICIAN",
                technicianId.toString(),
                before,
                technicianSnapshot(tech),
                request.reason().trim(),
                sourceIp,
                principal.sessionId()));

        eventPublisher.publishEvent(new TechnicianStatusChangedEvent(
                technicianId, tech.getVerificationStatus().name(), tech.isActiveStatus()));

        TechnicianIdentityDto refreshed = requireTechnicianIdentity(technicianId);
        return buildProfileResponse(refreshed, tech);
    }

    @Transactional
    public TechnicianSkillResponse verifySkill(
            UUID technicianId,
            UUID skillId,
            VerifySkillRequest request,
            AuthenticatedPrincipal principal,
            String sourceIp) {
        TechnicianSkillEntity skill = skillRepository
                .findById(skillId)
                .filter(s -> s.getTechnicianId().equals(technicianId))
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "SKILL_NOT_FOUND", "Technician skill not found"));
        boolean before = skill.isVerified();
        skill.setVerification(request.verified(), principal.userId(), Instant.now(clock));
        skillRepository.save(skill);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_SKILL_VERIFICATION_UPDATED",
                "TECHNICIAN_SKILL",
                skill.getId().toString(),
                Map.of("verified", before),
                Map.of(
                        "verified",
                        skill.isVerified(),
                        "serviceId",
                        skill.getServiceId().toString()),
                request.reason().trim(),
                sourceIp,
                principal.sessionId()));

        Map<UUID, String> names = catalogueLookupService.findServiceEnglishNames(List.of(skill.getServiceId()));
        return new TechnicianSkillResponse(
                skill.getId(),
                skill.getServiceId(),
                names.getOrDefault(skill.getServiceId(), skill.getServiceId().toString()),
                skill.getSkillLevel(),
                skill.isVerified(),
                skill.getVerifiedAt());
    }

    @Transactional
    public TechnicianDocumentResponse reviewDocument(
            UUID technicianId,
            UUID documentId,
            ReviewDocumentRequest request,
            AuthenticatedPrincipal principal,
            String sourceIp) {
        TechnicianDocumentEntity doc = documentRepository
                .findByIdAndTechnicianId(documentId, technicianId)
                .orElseThrow(() ->
                        new ApiException(HttpStatus.NOT_FOUND, "DOCUMENT_NOT_FOUND", "Technician document not found"));
        String beforeStatus = doc.getReviewStatus().name();
        doc.review(request.reviewStatus(), request.reviewNote().trim(), principal.userId(), Instant.now(clock));
        documentRepository.save(doc);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_DOCUMENT_REVIEWED",
                "TECHNICIAN_DOCUMENT",
                doc.getId().toString(),
                Map.of("reviewStatus", beforeStatus),
                Map.of(
                        "reviewStatus",
                        doc.getReviewStatus().name(),
                        "documentType",
                        doc.getDocumentType().name()),
                request.reviewNote().trim(),
                sourceIp,
                principal.sessionId()));

        return toDocumentResponse(doc, Map.of(principal.userId(), principal.displayName()));
    }

    @Transactional(readOnly = true)
    public DownloadedDocument downloadDocumentForAdmin(
            UUID technicianId, UUID documentId, AuthenticatedPrincipal principal, String sourceIp) {
        TechnicianDocumentEntity doc = documentRepository
                .findByIdAndTechnicianId(documentId, technicianId)
                .orElseThrow(() ->
                        new ApiException(HttpStatus.NOT_FOUND, "DOCUMENT_NOT_FOUND", "Technician document not found"));

        byte[] bytes = privateObjectStorage.load(doc.getStorageKey());

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "ADMIN_DOCUMENT_ACCESSED",
                "TECHNICIAN_DOCUMENT",
                doc.getId().toString(),
                null,
                Map.of(
                        "technicianId", technicianId.toString(),
                        "documentType", doc.getDocumentType().name(),
                        "sizeBytes", doc.getSizeBytes()),
                "Authorised admin accessed private technician verification document",
                sourceIp,
                principal.sessionId()));

        return new DownloadedDocument(doc.getOriginalFilename(), doc.getContentType(), bytes);
    }

    private TechnicianIdentityDto requireTechnicianIdentity(UUID technicianId) {
        return identityService
                .findTechnicianIdentity(technicianId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "TECHNICIAN_NOT_FOUND", "Technician not found"));
    }

    private TechnicianEntity getOrCreateTechnician(UUID technicianId) {
        return technicianRepository
                .findById(technicianId)
                .orElseGet(() -> technicianRepository.save(new TechnicianEntity(technicianId, Instant.now(clock))));
    }

    private void syncSkills(UUID technicianId, List<TechnicianSkillInput> inputs, Instant now) {
        Set<UUID> incomingServiceIds = new HashSet<>();
        for (TechnicianSkillInput input : inputs) {
            if (!incomingServiceIds.add(input.serviceId())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Duplicate serviceId in skills list");
            }
            if (catalogueLookupService.findServiceById(input.serviceId()).isEmpty()) {
                throw new ApiException(
                        HttpStatus.NOT_FOUND, "SERVICE_NOT_FOUND", "Service not found: " + input.serviceId());
            }
        }
        List<TechnicianSkillEntity> existing = skillRepository.findByTechnicianIdOrderByCreatedAtAsc(technicianId);
        Map<UUID, TechnicianSkillEntity> byServiceId =
                existing.stream().collect(Collectors.toMap(TechnicianSkillEntity::getServiceId, e -> e));

        for (TechnicianSkillEntity old : existing) {
            if (!incomingServiceIds.contains(old.getServiceId())) {
                skillRepository.delete(old);
            }
        }
        for (TechnicianSkillInput input : inputs) {
            TechnicianSkillEntity current = byServiceId.get(input.serviceId());
            if (current != null) {
                current.setSkillLevel(input.skillLevel());
                skillRepository.save(current);
            } else {
                skillRepository.save(new TechnicianSkillEntity(
                        UUID.randomUUID(), technicianId, input.serviceId(), input.skillLevel(), now));
            }
        }
    }

    private void syncAreas(UUID technicianId, List<TechnicianAreaInput> inputs, Instant now) {
        Set<UUID> incomingAreaIds = new HashSet<>();
        for (TechnicianAreaInput input : inputs) {
            if (!incomingAreaIds.add(input.serviceAreaId())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Duplicate serviceAreaId in service areas list");
            }
            if (!catalogueLookupService.areaExists(input.serviceAreaId())) {
                throw new ApiException(
                        HttpStatus.NOT_FOUND, "AREA_NOT_FOUND", "Service area not found: " + input.serviceAreaId());
            }
        }
        List<TechnicianServiceAreaEntity> existing = areaRepository.findByTechnicianIdOrderByPriorityAsc(technicianId);
        Map<UUID, TechnicianServiceAreaEntity> byAreaId =
                existing.stream().collect(Collectors.toMap(TechnicianServiceAreaEntity::getServiceAreaId, e -> e));

        for (TechnicianServiceAreaEntity old : existing) {
            if (!incomingAreaIds.contains(old.getServiceAreaId())) {
                areaRepository.delete(old);
            }
        }
        for (TechnicianAreaInput input : inputs) {
            TechnicianServiceAreaEntity current = byAreaId.get(input.serviceAreaId());
            if (current != null) {
                current.update(true, input.priority());
                areaRepository.save(current);
            } else {
                areaRepository.save(new TechnicianServiceAreaEntity(
                        UUID.randomUUID(), technicianId, input.serviceAreaId(), input.priority(), now));
            }
        }
    }

    private TechnicianProfileResponse buildProfileResponse(TechnicianIdentityDto identity, TechnicianEntity tech) {
        TrackingPresencePolicyView policy = resolveCurrentTrackingPolicy();
        List<TechnicianSkillEntity> skillEntities =
                skillRepository.findByTechnicianIdOrderByCreatedAtAsc(tech.getUserId());
        List<TechnicianServiceAreaEntity> areaEntities =
                areaRepository.findByTechnicianIdOrderByPriorityAsc(tech.getUserId());
        List<TechnicianDocumentEntity> docEntities =
                documentRepository.findByTechnicianIdOrderByUploadedAtDesc(tech.getUserId());
        List<TechnicianTermsAcceptanceEntity> termsEntities =
                termsRepository.findByTechnicianIdOrderByAcceptedAtDesc(tech.getUserId());

        Map<UUID, String> serviceNames = catalogueLookupService.findServiceEnglishNames(
                skillEntities.stream().map(TechnicianSkillEntity::getServiceId).toList());
        Map<UUID, String> areaNames = catalogueLookupService.findAreaNames(areaEntities.stream()
                .map(TechnicianServiceAreaEntity::getServiceAreaId)
                .toList());

        Set<UUID> actorIds = new HashSet<>();
        if (tech.getVerifiedBy() != null) {
            actorIds.add(tech.getVerifiedBy());
        }
        docEntities.forEach(d -> {
            if (d.getReviewedBy() != null) {
                actorIds.add(d.getReviewedBy());
            }
        });
        Map<UUID, String> actorNames = identityService.findDisplayNamesByIds(actorIds);

        List<TechnicianSkillResponse> skills = skillEntities.stream()
                .map(s -> new TechnicianSkillResponse(
                        s.getId(),
                        s.getServiceId(),
                        serviceNames.getOrDefault(
                                s.getServiceId(), s.getServiceId().toString()),
                        s.getSkillLevel(),
                        s.isVerified(),
                        s.getVerifiedAt()))
                .toList();

        List<TechnicianAreaResponse> areas = areaEntities.stream()
                .map(a -> new TechnicianAreaResponse(
                        a.getId(),
                        a.getServiceAreaId(),
                        areaNames.getOrDefault(
                                a.getServiceAreaId(), a.getServiceAreaId().toString()),
                        a.isActive(),
                        a.getPriority()))
                .toList();

        List<TechnicianDocumentResponse> docs =
                docEntities.stream().map(d -> toDocumentResponse(d, actorNames)).toList();

        List<TermsAcceptanceResponse> terms = termsEntities.stream()
                .map(t -> new TermsAcceptanceResponse(
                        t.getId(), t.getAgreementVersion(), t.isPlaceholderAgreement(), t.getAcceptedAt()))
                .toList();

        TechnicianEligibilityDto eligibility = evaluateEligibility(tech, policy, skillEntities, areaEntities);
        int completionPercent =
                computeCompletionPercent(identity, tech, skillEntities, areaEntities, docEntities, policy);

        return new TechnicianProfileResponse(
                identity.userId(),
                identity.phoneE164(),
                identity.displayName(),
                identity.accountStatus(),
                tech.getVerificationStatus(),
                tech.isActiveStatus(),
                tech.getExperienceYears(),
                tech.getBio(),
                tech.getPreferredLanguage(),
                tech.getSpokenLanguages(),
                tech.getEmergencyContactName(),
                tech.getEmergencyContactPhone(),
                tech.getAgreementVersion(),
                tech.getAgreementAcceptedAt(),
                policy.currentAgreementVersion(),
                policy.agreementIsPlaceholder(),
                tech.getVerificationReason(),
                tech.getVerifiedBy() == null ? null : actorNames.get(tech.getVerifiedBy()),
                tech.getVerifiedAt(),
                completionPercent,
                eligibility,
                skills,
                areas,
                docs,
                terms,
                tech.getCreatedAt(),
                tech.getUpdatedAt());
    }

    private TechnicianEligibilityDto evaluateEligibility(
            TechnicianEntity tech,
            TrackingPresencePolicyView policy,
            List<TechnicianSkillEntity> skills,
            List<TechnicianServiceAreaEntity> areas) {
        List<String> reasons = new ArrayList<>();
        boolean approved = tech.getVerificationStatus() == TechnicianVerificationStatus.APPROVED;
        if (!approved) {
            reasons.add("Account verification status is " + tech.getVerificationStatus() + " (APPROVED required)");
        }
        if (!tech.isActiveStatus()) {
            reasons.add("Technician profile is not active");
        }
        boolean termsAccepted = Objects.equals(policy.currentAgreementVersion(), tech.getAgreementVersion());
        if (!termsAccepted) {
            reasons.add("Current platform terms (" + policy.currentAgreementVersion() + ") must be accepted");
        }
        boolean profileComplete = !skills.isEmpty() && !areas.isEmpty();
        boolean canGoOnline = approved && tech.isActiveStatus() && termsAccepted;
        return new TechnicianEligibilityDto(
                tech.getUserId(),
                tech.getVerificationStatus(),
                tech.isActiveStatus(),
                termsAccepted,
                tech.getAgreementVersion(),
                policy.currentAgreementVersion(),
                profileComplete,
                canGoOnline,
                List.copyOf(reasons));
    }

    private int computeCompletionPercent(
            TechnicianIdentityDto identity,
            TechnicianEntity tech,
            List<TechnicianSkillEntity> skills,
            List<TechnicianServiceAreaEntity> areas,
            List<TechnicianDocumentEntity> docs,
            TrackingPresencePolicyView policy) {
        int score = 0;
        if (identity.displayName() != null && !identity.displayName().isBlank()) {
            score += 20;
        }
        if (!skills.isEmpty()) {
            score += 20;
        }
        if (!areas.isEmpty()) {
            score += 20;
        }
        if (!docs.isEmpty()) {
            score += 20;
        }
        if (Objects.equals(policy.currentAgreementVersion(), tech.getAgreementVersion())) {
            score += 20;
        }
        return score;
    }

    private List<TechnicianDocumentResponse> mapDocumentResponses(List<TechnicianDocumentEntity> docs) {
        if (docs.isEmpty()) {
            return List.of();
        }
        Set<UUID> reviewerIds = docs.stream()
                .map(TechnicianDocumentEntity::getReviewedBy)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> names = identityService.findDisplayNamesByIds(reviewerIds);
        return docs.stream().map(d -> toDocumentResponse(d, names)).toList();
    }

    private TechnicianDocumentResponse toDocumentResponse(TechnicianDocumentEntity doc, Map<UUID, String> actorNames) {
        return new TechnicianDocumentResponse(
                doc.getId(),
                doc.getDocumentType(),
                doc.getOriginalFilename(),
                doc.getContentType(),
                doc.getSizeBytes(),
                doc.getSha256Checksum(),
                doc.getReviewStatus(),
                doc.getReviewNote(),
                doc.getReviewedBy() == null ? null : actorNames.get(doc.getReviewedBy()),
                doc.getReviewedAt(),
                doc.isSyntheticTestFile(),
                doc.getUploadedAt());
    }

    private TrackingPresencePolicyView resolveCurrentTrackingPolicy() {
        return operationalPolicyLookupService.resolveTrackingPresencePolicy(Instant.now(clock));
    }

    private String sanitizeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "document";
        }
        String leaf = originalFilename.replace('\\', '/');
        int lastSlash = leaf.lastIndexOf('/');
        if (lastSlash >= 0) {
            leaf = leaf.substring(lastSlash + 1);
        }
        String cleaned = leaf.replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.length() > 120 ? cleaned.substring(0, 120) : cleaned;
    }

    private String truncateUserAgent(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        return userAgent.length() > 250 ? userAgent.substring(0, 250) : userAgent;
    }

    private Map<String, Object> technicianSnapshot(TechnicianEntity tech) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("verificationStatus", tech.getVerificationStatus().name());
        map.put("activeStatus", tech.isActiveStatus());
        map.put("experienceYears", tech.getExperienceYears());
        map.put("preferredLanguage", tech.getPreferredLanguage());
        map.put("agreementVersion", tech.getAgreementVersion());
        return map;
    }
}
