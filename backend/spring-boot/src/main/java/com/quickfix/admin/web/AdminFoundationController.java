package com.quickfix.admin.web;

import com.quickfix.admin.application.AdminFoundationService;
import com.quickfix.admin.web.dto.AdminOverviewResponse;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin Foundation", description = "Role-protected Phase 1 admin dashboard endpoints")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminFoundationController {

    private final AdminFoundationService adminFoundationService;

    public AdminFoundationController(AdminFoundationService adminFoundationService) {
        this.adminFoundationService = adminFoundationService;
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "Return Phase 1 admin dashboard overview summary")
    public AdminOverviewResponse overview(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return adminFoundationService.getOverview(principal);
    }

    @GetMapping("/config/status")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Super Admin only configuration area readiness endpoint")
    public Map<String, String> configStatus() {
        return Map.of("area", "CONFIG", "status", "PHASE_1_FOUNDATION_READY");
    }

    @GetMapping("/finance/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','FINANCE_ADMIN')")
    @Operation(summary = "Finance Admin remittance area readiness endpoint")
    public Map<String, String> financeStatus() {
        return Map.of("area", "FINANCE", "status", "PHASE_1_FOUNDATION_READY");
    }

    @GetMapping("/operations/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Operations Admin technician/dispatch area readiness endpoint")
    public Map<String, String> operationsStatus() {
        return Map.of("area", "OPERATIONS", "status", "PHASE_1_FOUNDATION_READY");
    }

    @GetMapping("/support/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','SUPPORT_AGENT')")
    @Operation(summary = "Support Agent complaints area readiness endpoint")
    public Map<String, String> supportStatus() {
        return Map.of("area", "SUPPORT", "status", "PHASE_1_FOUNDATION_READY");
    }
}
