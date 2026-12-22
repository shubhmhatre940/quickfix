package com.quickfix.admin.application;

import com.quickfix.admin.web.dto.SeededPilotTechnicianDto;
import com.quickfix.catalogue.api.AreaOptionDto;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.catalogue.api.ServiceOptionDto;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.identity.api.TechnicianIdentityDto;
import com.quickfix.presence.api.PresenceStateService;
import com.quickfix.shared.config.QuickFixAuthProperties;
import com.quickfix.technician.api.TechnicianDispatchLookupService;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Local/test-only synthetic pilot technician seeder creating 6 approved, online technicians
 * around Azad Nagar, Andheri West (19.1330, 72.8295) across all dispatch wave bands.
 * Strictly disabled in staging and production via {@code @Profile({"local", "test"})}.
 */
@Service
@Profile({"local", "test"})
public class LocalPilotTechniciansSeeder {

    private static final String FALLBACK_DEV_PASSWORD = "LocalTestTech!2026";

    private static final List<SeedTechSpec> SPECS = List.of(
            // Wave 1 (0–1 km from Azad Nagar 19.1330, 72.8295)
            new SeedTechSpec("+919000050001", "Aarav TestTech", "en", 19.1348, 72.8308, "elec-"),
            new SeedTechSpec("+919000050002", "Vihaan TestTech", "hi", 19.1282, 72.8260, "elec-"),
            // Wave 2 (1–2 km)
            new SeedTechSpec("+919000050003", "Rohan TestTech", "mr", 19.1445, 72.8330, "plum-"),
            new SeedTechSpec("+919000050004", "Kabir TestTech", "en", 19.1190, 72.8210, "elec-"),
            // Wave 3 (2–3 km)
            new SeedTechSpec("+919000050005", "Pranav TestTech", "hi", 19.1550, 72.8340, "carp-"),
            // Max-radius wave (3–5 km)
            new SeedTechSpec("+919000050006", "Siddharth TestTech", "mr", 19.1670, 72.8420, "all"));

    private final IdentityAdminSummaryService identitySummaryService;
    private final CatalogueLookupService catalogueLookupService;
    private final OperationalPolicyLookupService policyLookupService;
    private final TechnicianDispatchLookupService technicianLookupService;
    private final PresenceStateService presenceStateService;
    private final QuickFixAuthProperties authProperties;
    private final Clock clock;

    public LocalPilotTechniciansSeeder(
            IdentityAdminSummaryService identitySummaryService,
            CatalogueLookupService catalogueLookupService,
            OperationalPolicyLookupService policyLookupService,
            TechnicianDispatchLookupService technicianLookupService,
            PresenceStateService presenceStateService,
            QuickFixAuthProperties authProperties,
            Clock clock) {
        this.identitySummaryService = identitySummaryService;
        this.catalogueLookupService = catalogueLookupService;
        this.policyLookupService = policyLookupService;
        this.technicianLookupService = technicianLookupService;
        this.presenceStateService = presenceStateService;
        this.authProperties = authProperties;
        this.clock = clock;
    }

    @Transactional
    public List<SeededPilotTechnicianDto> seedSixPilotTechnicians() {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView trackingPolicy = policyLookupService.resolveTrackingPresencePolicy(now);
        List<ServiceOptionDto> services = catalogueLookupService.listActiveServices();
        UUID azadNagarAreaId = catalogueLookupService.listActiveAreas().stream()
                .map(AreaOptionDto::areaId)
                .findFirst()
                .orElse(null);

        Map<String, TechnicianIdentityDto> existingByPhone = identitySummaryService.listTechnicianIdentities().stream()
                .filter(t -> t.phoneE164() != null)
                .collect(Collectors.toMap(TechnicianIdentityDto::phoneE164, t -> t, (a, b) -> a));

        String rawPassword = authProperties.devSeedTechPassword() != null
                        && !authProperties.devSeedTechPassword().isBlank()
                ? authProperties.devSeedTechPassword()
                : FALLBACK_DEV_PASSWORD;

        List<SeededPilotTechnicianDto> result = new ArrayList<>();
        for (SeedTechSpec spec : SPECS) {
            TechnicianIdentityDto identity = existingByPhone.get(spec.phoneE164());
            if (identity == null) {
                identity = identitySummaryService.createTechnicianAccount(
                        spec.phoneE164(), spec.displayName(), rawPassword);
            }

            List<UUID> matchingServiceIds = services.stream()
                    .filter(s -> "all".equals(spec.slugPrefix())
                            || s.slug().startsWith(spec.slugPrefix())
                            || s.slug().startsWith("elec-"))
                    .map(ServiceOptionDto::serviceId)
                    .toList();

            technicianLookupService.provisionApprovedPilotTechnician(
                    identity.userId(),
                    matchingServiceIds,
                    azadNagarAreaId,
                    spec.language(),
                    trackingPolicy.currentAgreementVersion(),
                    spec.latitude(),
                    spec.longitude(),
                    now);

            presenceStateService.goOnlineForLocalSeed(identity.userId(), spec.latitude(), spec.longitude(), 15.0f, now);

            String masked = "***" + spec.phoneE164().substring(spec.phoneE164().length() - 2);
            result.add(new SeededPilotTechnicianDto(
                    identity.userId(),
                    spec.displayName(),
                    masked,
                    spec.language(),
                    spec.latitude(),
                    spec.longitude(),
                    matchingServiceIds.size(),
                    "AVAILABLE"));
        }
        return result;
    }

    private record SeedTechSpec(
            String phoneE164,
            String displayName,
            String language,
            double latitude,
            double longitude,
            String slugPrefix) {}
}
