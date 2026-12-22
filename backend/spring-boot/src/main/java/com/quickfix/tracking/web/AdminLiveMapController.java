package com.quickfix.tracking.web;

import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.tracking.application.AdminLiveMapService;
import com.quickfix.tracking.web.dto.AdminLiveMapResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operational live map endpoint (Plan V2.0 Section 12.2). Restricted to SUPER_ADMIN and
 * OPERATIONS_ADMIN with every access recorded in audit_logs.
 */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin Live Operations Map", description = "Authorised real-time operations map snapshot")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminLiveMapController {

    private final AdminLiveMapService adminLiveMapService;

    public AdminLiveMapController(AdminLiveMapService adminLiveMapService) {
        this.adminLiveMapService = adminLiveMapService;
    }

    @GetMapping("/live-map")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "View authorised current technician locations and open dispatch requests (audit logged)")
    public AdminLiveMapResponseDto getLiveMap(
            @AuthenticationPrincipal AuthenticatedPrincipal principal, HttpServletRequest request) {
        return adminLiveMapService.getLiveOperationsMap(principal, request.getRemoteAddr());
    }
}
