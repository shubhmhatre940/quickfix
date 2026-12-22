package com.quickfix.technician.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.identity.api.TechnicianIdentityDto;
import com.quickfix.technician.api.SkillLevel;
import com.quickfix.technician.api.TechnicianCancellationResultDto;
import com.quickfix.technician.api.TechnicianDispatchLookupService;
import com.quickfix.technician.api.TechnicianDispatchProfileDto;
import com.quickfix.technician.api.TechnicianTrackingSummaryDto;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import com.quickfix.technician.domain.TechnicianCancellationEntity;
import com.quickfix.technician.domain.TechnicianEntity;
import com.quickfix.technician.domain.TechnicianServiceAreaEntity;
import com.quickfix.technician.domain.TechnicianSkillEntity;
import com.quickfix.technician.domain.TechnicianTermsAcceptanceEntity;
import com.quickfix.technician.repository.TechnicianCancellationRepository;
import com.quickfix.technician.repository.TechnicianRepository;
import com.quickfix.technician.repository.TechnicianServiceAreaRepository;
import com.quickfix.technician.repository.TechnicianSkillRepository;
import com.quickfix.technician.repository.TechnicianTermsAcceptanceRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TechnicianDispatchLookupServiceImpl implements TechnicianDispatchLookupService {

    private static final int REVIEW_THRESHOLD_CANCELLATIONS = 3;
    private static final int REVIEW_WINDOW_DAYS = 7;

    private final TechnicianRepository technicianRepository;
    private final TechnicianSkillRepository skillRepository;
    private final TechnicianServiceAreaRepository areaRepository;
    private final TechnicianCancellationRepository cancellationRepository;
    private final TechnicianTermsAcceptanceRepository termsRepository;
    private final IdentityAdminSummaryService identitySummaryService;
    private final AuditService auditService;

    public TechnicianDispatchLookupServiceImpl(
            TechnicianRepository technicianRepository,
            TechnicianSkillRepository skillRepository,
            TechnicianServiceAreaRepository areaRepository,
            TechnicianCancellationRepository cancellationRepository,
            TechnicianTermsAcceptanceRepository termsRepository,
            IdentityAdminSummaryService identitySummaryService,
            AuditService auditService) {
        this.technicianRepository = technicianRepository;
        this.skillRepository = skillRepository;
        this.areaRepository = areaRepository;
        this.cancellationRepository = cancellationRepository;
        this.termsRepository = termsRepository;
        this.identitySummaryService = identitySummaryService;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TechnicianDispatchProfileDto> findCandidateProfilesForServiceAndArea(
            UUID serviceId, UUID serviceAreaId, Instant now) {
        List<TechnicianEntity> technicians = technicianRepository.findAllByOrderByCreatedAtDesc();
        if (technicians.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = technicians.stream().map(TechnicianEntity::getUserId).toList();
        Map<UUID, TechnicianIdentityDto> identities = identitySummaryService.listTechnicianIdentities().stream()
                .collect(Collectors.toMap(TechnicianIdentityDto::userId, i -> i, (a, b) -> a));

        Set<UUID> verifiedSkillTechs = new HashSet<>();
        for (TechnicianSkillEntity skill : skillRepository.findByTechnicianIdIn(ids)) {
            if (skill.isVerified() && skill.getServiceId().equals(serviceId)) {
                verifiedSkillTechs.add(skill.getTechnicianId());
            }
        }

        Set<UUID> areaCoveredTechs = new HashSet<>();
        for (TechnicianServiceAreaEntity area : areaRepository.findByTechnicianIdIn(ids)) {
            if (area.isActive()
                    && (serviceAreaId == null || area.getServiceAreaId().equals(serviceAreaId))) {
                areaCoveredTechs.add(area.getTechnicianId());
            }
        }

        Map<UUID, TechnicianRepository.BaseCoordinateProjection> baseCoords = new HashMap<>();
        for (TechnicianRepository.BaseCoordinateProjection proj : technicianRepository.findAllBaseCoordinates()) {
            baseCoords.put(proj.getTechnicianId(), proj);
        }

        Instant sevenDaysAgo = now.minus(Duration.ofDays(REVIEW_WINDOW_DAYS));

        return technicians.stream()
                .map(tech -> {
                    UUID techId = tech.getUserId();
                    TechnicianIdentityDto identity = identities.get(techId);
                    String displayName = identity != null ? identity.displayName() : "Technician";
                    TechnicianRepository.BaseCoordinateProjection base = baseCoords.get(techId);
                    long recentCancels = cancellationRepository.countByTechnicianIdAndCancelledAtGreaterThanEqual(
                            techId, sevenDaysAgo);
                    return new TechnicianDispatchProfileDto(
                            techId,
                            displayName,
                            extractFirstName(displayName),
                            identity != null ? identity.phoneE164() : null,
                            tech.getPreferredLanguage(),
                            identity != null ? identity.accountStatus() : "LOCKED",
                            tech.getVerificationStatus(),
                            tech.isActiveStatus(),
                            verifiedSkillTechs.contains(techId),
                            serviceAreaId == null || areaCoveredTechs.contains(techId),
                            base != null ? base.getLatitude() : null,
                            base != null ? base.getLongitude() : null,
                            tech.getCompletedJobsCount(),
                            tech.getCancelledJobsCount(),
                            recentCancels,
                            tech.getRatingAvgX100(),
                            tech.getLastOfferedAt(),
                            tech.getLastAssignedAt(),
                            tech.isReliabilityReviewRequired());
                })
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TechnicianTrackingSummaryDto> findTechnicianSummary(UUID technicianId) {
        if (technicianId == null) {
            return Optional.empty();
        }
        Optional<TechnicianIdentityDto> identity = identitySummaryService.findTechnicianIdentity(technicianId);
        Optional<TechnicianEntity> tech = technicianRepository.findById(technicianId);
        if (identity.isEmpty() && tech.isEmpty()) {
            return Optional.empty();
        }
        String displayName = identity.map(TechnicianIdentityDto::displayName).orElse("Technician");
        String phone = identity.map(TechnicianIdentityDto::phoneE164).orElse(null);
        String lang = tech.map(TechnicianEntity::getPreferredLanguage).orElse("en");
        return Optional.of(new TechnicianTrackingSummaryDto(
                technicianId, extractFirstName(displayName), displayName, phone, lang));
    }

    @Override
    @Transactional
    public void recordOfferSent(UUID technicianId, Instant now) {
        technicianRepository.findById(technicianId).ifPresent(tech -> {
            tech.recordOfferSent(now);
            technicianRepository.save(tech);
        });
    }

    @Override
    @Transactional
    public void recordAssignmentWon(UUID technicianId, Instant now) {
        technicianRepository.findById(technicianId).ifPresent(tech -> {
            tech.recordAssignmentWon(now);
            technicianRepository.save(tech);
        });
    }

    @Override
    @Transactional
    public TechnicianCancellationResultDto recordPostAcceptanceCancellation(
            UUID technicianId, UUID serviceRequestId, String reason, Instant now) {
        String safeReason =
                (reason == null || reason.isBlank()) ? "Technician cancelled after acceptance" : reason.trim();
        cancellationRepository.save(
                new TechnicianCancellationEntity(UUID.randomUUID(), technicianId, serviceRequestId, safeReason, now));
        long countIn7d = cancellationRepository.countByTechnicianIdAndCancelledAtGreaterThanEqual(
                technicianId, now.minus(Duration.ofDays(REVIEW_WINDOW_DAYS)));
        boolean openReview = countIn7d >= REVIEW_THRESHOLD_CANCELLATIONS;

        technicianRepository.findById(technicianId).ifPresent(tech -> {
            tech.recordPostAcceptanceCancellation(openReview, now);
            technicianRepository.save(tech);
        });

        if (openReview) {
            auditService.record(new AuditEventCommand(
                    null,
                    "SYSTEM",
                    "TECHNICIAN_RELIABILITY_REVIEW_OPENED",
                    "TECHNICIAN",
                    technicianId.toString(),
                    null,
                    Map.of(
                            "cancellationsIn7Days", countIn7d,
                            "threshold", REVIEW_THRESHOLD_CANCELLATIONS,
                            "latestRequestId", serviceRequestId.toString()),
                    "Technician reached 3+ post-acceptance cancellations within 7 days; admin review opened",
                    "system",
                    null));
        }

        return new TechnicianCancellationResultDto(countIn7d, openReview);
    }

    @Override
    @Transactional
    public void setBaseLocation(UUID technicianId, double latitude, double longitude) {
        technicianRepository.updateBaseLocation(technicianId, longitude, latitude);
    }

    @Override
    @Transactional
    public void provisionApprovedPilotTechnician(
            UUID technicianId,
            List<UUID> serviceIds,
            UUID serviceAreaId,
            String preferredLanguage,
            String agreementVersion,
            double baseLatitude,
            double baseLongitude,
            Instant now) {
        TechnicianEntity tech =
                technicianRepository.findById(technicianId).orElseGet(() -> new TechnicianEntity(technicianId, now));
        tech.updateProfile(
                4,
                "Synthetic local/test pilot technician (TEST MODE)",
                preferredLanguage,
                "en,hi,mr",
                "Test Emergency Contact",
                "+919000099999",
                now);
        tech.recordAgreementAccepted(agreementVersion, now);
        tech.updateVerification(
                TechnicianVerificationStatus.APPROVED, true, "Local/test synthetic seed approval", null, now);
        technicianRepository.saveAndFlush(tech);
        technicianRepository.updateBaseLocation(technicianId, baseLongitude, baseLatitude);

        if (termsRepository
                .findByTechnicianIdAndAgreementVersion(technicianId, agreementVersion)
                .isEmpty()) {
            termsRepository.save(new TechnicianTermsAcceptanceEntity(
                    UUID.randomUUID(), technicianId, agreementVersion, true, now, "127.0.0.1", "local-seed"));
        }

        if (serviceIds != null) {
            for (UUID serviceId : serviceIds) {
                TechnicianSkillEntity skill = skillRepository
                        .findByTechnicianIdAndServiceId(technicianId, serviceId)
                        .orElseGet(() -> new TechnicianSkillEntity(
                                UUID.randomUUID(), technicianId, serviceId, SkillLevel.STANDARD, now));
                skill.setVerification(true, null, now);
                skillRepository.save(skill);
            }
        }

        if (serviceAreaId != null) {
            boolean alreadyCovered = areaRepository.findByTechnicianIdOrderByPriorityAsc(technicianId).stream()
                    .anyMatch(a -> a.getServiceAreaId().equals(serviceAreaId));
            if (!alreadyCovered) {
                areaRepository.save(
                        new TechnicianServiceAreaEntity(UUID.randomUUID(), technicianId, serviceAreaId, 1, now));
            }
        }
    }

    private String extractFirstName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return "Technician";
        }
        String trimmed = displayName.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }
}
