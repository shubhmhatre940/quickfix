package com.quickfix.configpolicy.web;

import com.quickfix.configpolicy.api.DispatchPolicyView;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.configpolicy.api.WarrantyPolicyView;
import com.quickfix.configpolicy.api.WeeklyRemittancePolicyView;
import com.quickfix.configpolicy.application.OperationalPolicyService;
import com.quickfix.configpolicy.web.dto.ApproveOperationalPolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateDispatchPolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateTrackingPresencePolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateWarrantyPolicyRequest;
import com.quickfix.configpolicy.web.dto.CreateWeeklyRemittancePolicyRequest;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/config")
@Tag(
        name = "Admin Operational Policies",
        description = "Effective-dated dispatch waves, operating hours, warranty, and weekly remittance policies")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminConfigPolicyController {

    private final OperationalPolicyService operationalPolicyService;

    public AdminConfigPolicyController(OperationalPolicyService operationalPolicyService) {
        this.operationalPolicyService = operationalPolicyService;
    }

    @GetMapping("/dispatch-policies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List effective-dated dispatch wave and operating hours policy versions")
    public List<DispatchPolicyView> listDispatchPolicies() {
        return operationalPolicyService.listDispatchPolicies();
    }

    @PostMapping("/dispatch-policies")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Create a new effective-dated dispatch and operating hours policy version")
    public DispatchPolicyView createDispatchPolicy(
            @Valid @RequestBody CreateDispatchPolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.createDispatchPolicy(request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/dispatch-policies/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve a dispatch policy awaiting second Super Admin approval")
    public DispatchPolicyView approveDispatchPolicy(
            @PathVariable UUID id,
            @Valid @RequestBody ApproveOperationalPolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.approveDispatchPolicy(id, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/warranty-policies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List effective-dated workmanship warranty policy versions")
    public List<WarrantyPolicyView> listWarrantyPolicies() {
        return operationalPolicyService.listWarrantyPolicies();
    }

    @PostMapping("/warranty-policies")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Create a new effective-dated workmanship warranty policy version")
    public WarrantyPolicyView createWarrantyPolicy(
            @Valid @RequestBody CreateWarrantyPolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.createWarrantyPolicy(request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/warranty-policies/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve a warranty policy awaiting second Super Admin approval")
    public WarrantyPolicyView approveWarrantyPolicy(
            @PathVariable UUID id,
            @Valid @RequestBody ApproveOperationalPolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.approveWarrantyPolicy(id, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/remittance-policies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List effective-dated weekly commission remittance policy versions")
    public List<WeeklyRemittancePolicyView> listRemittancePolicies() {
        return operationalPolicyService.listWeeklyRemittancePolicies();
    }

    @PostMapping("/remittance-policies")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Create a new effective-dated weekly commission remittance policy version")
    public WeeklyRemittancePolicyView createRemittancePolicy(
            @Valid @RequestBody CreateWeeklyRemittancePolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.createWeeklyRemittancePolicy(request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/remittance-policies/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve a weekly remittance policy awaiting second Super Admin approval")
    public WeeklyRemittancePolicyView approveRemittancePolicy(
            @PathVariable UUID id,
            @Valid @RequestBody ApproveOperationalPolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.approveWeeklyRemittancePolicy(id, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/tracking-policies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List effective-dated tracking, staleness, session expiry, and retention policy versions")
    public List<TrackingPresencePolicyView> listTrackingPolicies() {
        return operationalPolicyService.listTrackingPresencePolicies();
    }

    @PostMapping("/tracking-policies")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Create a new effective-dated tracking and presence policy version")
    public TrackingPresencePolicyView createTrackingPolicy(
            @Valid @RequestBody CreateTrackingPresencePolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.createTrackingPresencePolicy(request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/tracking-policies/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve a tracking policy awaiting second Super Admin approval")
    public TrackingPresencePolicyView approveTrackingPolicy(
            @PathVariable UUID id,
            @Valid @RequestBody ApproveOperationalPolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return operationalPolicyService.approveTrackingPresencePolicy(id, request, principal, resolveIp(httpRequest));
    }

    private String resolveIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
