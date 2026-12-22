package com.quickfix.dispatch.web;

import com.quickfix.dispatch.application.DispatchEngineService;
import com.quickfix.dispatch.web.dto.AdminOpenRequestSummaryDto;
import com.quickfix.dispatch.web.dto.AdminRequestDetailDto;
import com.quickfix.dispatch.web.dto.ManualAssignRequest;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operational admin dispatch controls (Plan V2.0 Section 12.2): open requests, offer history,
 * NO_TECHNICIAN alert queue, manual assignment with mandatory reason, and manual retry.
 */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin Dispatch Operations", description = "Live dispatch monitoring, alerts, and manual assignment")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminDispatchController {

    private final DispatchEngineService dispatchEngineService;

    public AdminDispatchController(DispatchEngineService dispatchEngineService) {
        this.dispatchEngineService = dispatchEngineService;
    }

    @GetMapping("/dispatch/requests")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','SUPPORT_AGENT')")
    @Operation(summary = "List open booking requests with current dispatch wave and assignment status")
    public List<AdminOpenRequestSummaryDto> listOpenRequests() {
        return dispatchEngineService.listOpenRequestsForAdmin();
    }

    @GetMapping("/dispatch/alerts/no-technician")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "List NO_TECHNICIAN requests awaiting admin attention or manual assignment")
    public List<AdminOpenRequestSummaryDto> listNoTechnicianAlerts() {
        return dispatchEngineService.listNoTechnicianAlertsForAdmin();
    }

    @GetMapping("/dispatch/requests/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','SUPPORT_AGENT')")
    @Operation(summary = "Get booking request dispatch detail including full wave and offer history")
    public AdminRequestDetailDto getRequestDetail(@PathVariable UUID id) {
        return dispatchEngineService.getAdminRequestDetail(id);
    }

    @PostMapping("/requests/{id}/assign")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Manually assign a technician to a request with mandatory reason (audit logged)")
    public AdminRequestDetailDto manualAssign(
            @PathVariable UUID id,
            @Valid @RequestBody ManualAssignRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return dispatchEngineService.manualAssignByAdmin(
                id, request.technicianId(), request.reason(), principal, httpRequest.getRemoteAddr());
    }

    @PostMapping("/requests/{id}/retry-dispatch")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Restart automated dispatch waves for a NO_TECHNICIAN request (audit logged)")
    public AdminRequestDetailDto retryNoTechnician(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return dispatchEngineService.adminRetryNoTechnician(id, principal, httpRequest.getRemoteAddr());
    }
}
