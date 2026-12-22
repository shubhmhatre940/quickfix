package com.quickfix.tracking.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.booking.api.BookingDispatchPort;
import com.quickfix.booking.api.BookingDispatchView;
import com.quickfix.booking.api.BookingStatus;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.OnlineTechnicianPresenceDto;
import com.quickfix.presence.api.PresenceStateService;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.technician.api.TechnicianDispatchLookupService;
import com.quickfix.technician.api.TechnicianTrackingSummaryDto;
import com.quickfix.tracking.web.dto.AdminLiveMapResponseDto;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminLiveMapService {

    private final PresenceStateService presenceStateService;
    private final BookingDispatchPort bookingDispatchPort;
    private final TechnicianDispatchLookupService technicianLookupService;
    private final OperationalPolicyLookupService policyLookupService;
    private final AuditService auditService;
    private final Clock clock;

    public AdminLiveMapService(
            PresenceStateService presenceStateService,
            BookingDispatchPort bookingDispatchPort,
            TechnicianDispatchLookupService technicianLookupService,
            OperationalPolicyLookupService policyLookupService,
            AuditService auditService,
            Clock clock) {
        this.presenceStateService = presenceStateService;
        this.bookingDispatchPort = bookingDispatchPort;
        this.technicianLookupService = technicianLookupService;
        this.policyLookupService = policyLookupService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public AdminLiveMapResponseDto getLiveOperationsMap(AuthenticatedPrincipal principal, String sourceIp) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        List<OnlineTechnicianPresenceDto> presences = presenceStateService.listTechniciansWithCoordinates();
        List<BookingDispatchView> openRequests = bookingDispatchPort.listOpenRequestsForOperations();

        Map<UUID, String> techNames = new HashMap<>();
        List<AdminLiveMapResponseDto.AdminMapTechnicianDto> techDtos = presences.stream()
                .map(p -> {
                    String name = techNames.computeIfAbsent(p.technicianId(), id -> technicianLookupService
                            .findTechnicianSummary(id)
                            .map(TechnicianTrackingSummaryDto::displayName)
                            .orElse("Technician"));
                    String displayLocationState = resolveAdminLocationBadge(p);
                    return new AdminLiveMapResponseDto.AdminMapTechnicianDto(
                            p.technicianId(),
                            name,
                            p.online(),
                            p.status().name(),
                            displayLocationState,
                            p.locationMode().name(),
                            p.stale(),
                            p.latitude(),
                            p.longitude(),
                            p.accuracyM(),
                            p.locationAt(),
                            p.onlineUntil());
                })
                .toList();

        List<AdminLiveMapResponseDto.AdminMapRequestDto> reqDtos = openRequests.stream()
                .map(r -> {
                    String assignedName = r.assignedTechnicianId() == null
                            ? null
                            : techNames.computeIfAbsent(r.assignedTechnicianId(), id -> technicianLookupService
                                    .findTechnicianSummary(id)
                                    .map(TechnicianTrackingSummaryDto::displayName)
                                    .orElse("Technician"));
                    return new AdminLiveMapResponseDto.AdminMapRequestDto(
                            r.id(),
                            r.bookingCode(),
                            r.serviceName(),
                            r.status().name(),
                            r.currentWave(),
                            r.reassignmentCount(),
                            r.localitySummary(),
                            r.latitude(),
                            r.longitude(),
                            r.assignedTechnicianId(),
                            assignedName,
                            r.visitFeePaise(),
                            r.createdAt(),
                            r.noTechnicianAt());
                })
                .toList();

        int onlineCount = (int) techDtos.stream()
                .filter(AdminLiveMapResponseDto.AdminMapTechnicianDto::online)
                .count();
        int liveCount = (int) techDtos.stream()
                .filter(t -> t.online() && "LIVE".equals(t.locationState()))
                .count();
        int degradedCount = (int) techDtos.stream()
                .filter(t -> t.online() && "DEGRADED".equals(t.locationState()))
                .count();
        int staleCount = (int) techDtos.stream()
                .filter(t -> t.online() && "STALE".equals(t.locationState()))
                .count();
        int noTechAlerts = (int) openRequests.stream()
                .filter(r -> r.status() == BookingStatus.NO_TECHNICIAN)
                .count();

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "ADMIN_LIVE_MAP_VIEWED",
                "LIVE_OPERATIONS_MAP",
                "PILOT_MAP",
                null,
                Map.of(
                        "onlineTechnicians", onlineCount,
                        "liveTechnicians", liveCount,
                        "staleTechnicians", staleCount,
                        "openRequests", reqDtos.size(),
                        "noTechnicianAlerts", noTechAlerts),
                "Authorised operational admin accessed live operations map",
                sourceIp,
                principal.sessionId()));

        return new AdminLiveMapResponseDto(
                now,
                policy.staleThresholdSeconds(),
                onlineCount,
                liveCount,
                degradedCount,
                staleCount,
                reqDtos.size(),
                noTechAlerts,
                techDtos,
                reqDtos);
    }

    private String resolveAdminLocationBadge(OnlineTechnicianPresenceDto p) {
        if (!p.online()) {
            return "OFFLINE";
        }
        if (p.stale() || p.locationState() == LocationState.STALE) {
            return "STALE";
        }
        if (p.locationState() == LocationState.DEGRADED) {
            return "DEGRADED";
        }
        if (p.locationState() == LocationState.LIVE) {
            return "LIVE";
        }
        return "STALE";
    }
}
