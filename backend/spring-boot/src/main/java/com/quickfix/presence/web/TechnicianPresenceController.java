package com.quickfix.presence.web;

import com.quickfix.presence.api.PresenceSessionView;
import com.quickfix.presence.application.PresenceService;
import com.quickfix.presence.web.dto.GoOnlineRequest;
import com.quickfix.presence.web.dto.UpdateLocationModeRequest;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/technician/me")
@Tag(
        name = "Technician Presence",
        description = "Online/offline presence state machine, session renewal, and tracking mode control")
@SecurityRequirement(name = "technicianCookieAuth")
public class TechnicianPresenceController {

    private final PresenceService presenceService;

    public TechnicianPresenceController(PresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @GetMapping("/presence")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Return current presence state, location freshness, session expiry, and tracking intervals")
    public PresenceSessionView getPresence(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return presenceService.getPresence(principal.userId());
    }

    @PostMapping("/online")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Go online after verifying approval, accepted terms, and an initial valid GPS fix")
    public PresenceSessionView goOnline(
            @Valid @RequestBody GoOnlineRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return presenceService.goOnline(principal.userId(), request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/online/renew")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Renew the active online session expiry window")
    public PresenceSessionView renewSession(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, HttpServletRequest httpRequest) {
        return presenceService.renewSession(principal.userId(), principal, resolveIp(httpRequest));
    }

    @PostMapping("/pause")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Pause availability while remaining signed in")
    public PresenceSessionView pause(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, HttpServletRequest httpRequest) {
        return presenceService.pause(principal.userId(), principal, resolveIp(httpRequest));
    }

    @PostMapping("/resume")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Resume AVAILABLE status from PAUSED or LOCATION_STALE while session is active")
    public PresenceSessionView resume(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, HttpServletRequest httpRequest) {
        return presenceService.resume(principal.userId(), principal, resolveIp(httpRequest));
    }

    @PostMapping("/offline")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Go offline immediately and stop accepting location updates for this session")
    public PresenceSessionView goOffline(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, HttpServletRequest httpRequest) {
        return presenceService.goOffline(principal.userId(), principal, resolveIp(httpRequest));
    }

    @PatchMapping("/location-mode")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Switch location update mode (WAITING, EN_ROUTE, ARRIVED)")
    public PresenceSessionView updateLocationMode(
            @Valid @RequestBody UpdateLocationModeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return presenceService.updateLocationMode(principal.userId(), request.locationMode());
    }

    private String resolveIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
