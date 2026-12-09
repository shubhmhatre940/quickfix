package com.quickfix.pricing.web;

import com.quickfix.pricing.api.CancellationActorType;
import com.quickfix.pricing.api.CommercialPolicyResolver;
import com.quickfix.pricing.api.CommissionScopeType;
import com.quickfix.pricing.api.ResolvedCommercialSnapshot;
import com.quickfix.pricing.application.PricingConfigService;
import com.quickfix.pricing.web.dto.ApprovePolicyRequest;
import com.quickfix.pricing.web.dto.CancellationPolicyResponse;
import com.quickfix.pricing.web.dto.CommissionRuleResponse;
import com.quickfix.pricing.web.dto.CreateCancellationPolicyRequest;
import com.quickfix.pricing.web.dto.CreateCommissionRuleRequest;
import com.quickfix.pricing.web.dto.UpsertVisitFeeRequest;
import com.quickfix.pricing.web.dto.VisitFeeConfigResponse;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/config")
@Tag(
        name = "Admin Commercial Pricing & Policies",
        description =
                "Append-only effective-dated visiting fees, commission rules, cancellation policies, and resolver")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminPricingController {

    private final PricingConfigService pricingConfigService;
    private final CommercialPolicyResolver commercialPolicyResolver;
    private final Clock clock;

    public AdminPricingController(
            PricingConfigService pricingConfigService, CommercialPolicyResolver commercialPolicyResolver, Clock clock) {
        this.pricingConfigService = pricingConfigService;
        this.commercialPolicyResolver = commercialPolicyResolver;
        this.clock = clock;
    }

    @GetMapping("/visit-fees")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List effective-dated visiting fee versions (in integer paise)")
    public List<VisitFeeConfigResponse> listVisitFees(
            @RequestParam(required = false) UUID serviceId, @RequestParam(required = false) UUID areaId) {
        return pricingConfigService.listVisitFees(serviceId, areaId);
    }

    @PutMapping("/visit-fees/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Create a new effective-dated visiting fee version for a service")
    public VisitFeeConfigResponse upsertVisitFee(
            @PathVariable("id") UUID serviceId,
            @Valid @RequestBody UpsertVisitFeeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return pricingConfigService.createVisitFeeVersion(serviceId, request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/visit-fees/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve a visiting fee version awaiting second Super Admin approval")
    public VisitFeeConfigResponse approveVisitFee(
            @PathVariable UUID id,
            @Valid @RequestBody ApprovePolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return pricingConfigService.approveVisitFee(id, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/commission-rules")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List versioned commission rules across all precedence scopes")
    public List<CommissionRuleResponse> listCommissionRules(
            @RequestParam(required = false) CommissionScopeType scopeType) {
        return pricingConfigService.listCommissionRules(scopeType);
    }

    @PostMapping("/commission-rules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Create a new effective-dated commission rule version")
    public CommissionRuleResponse createCommissionRule(
            @Valid @RequestBody CreateCommissionRuleRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return pricingConfigService.createCommissionRule(request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/commission-rules/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve a commission rule version awaiting second Super Admin approval")
    public CommissionRuleResponse approveCommissionRule(
            @PathVariable UUID id,
            @Valid @RequestBody ApprovePolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return pricingConfigService.approveCommissionRule(id, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/cancellation-policies")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List effective-dated cancellation and no-show policies")
    public List<CancellationPolicyResponse> listCancellationPolicies(
            @RequestParam(required = false) CancellationActorType actorType) {
        return pricingConfigService.listCancellationPolicies(actorType);
    }

    @PostMapping("/cancellation-policies")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Create a new effective-dated cancellation or no-show policy version")
    public CancellationPolicyResponse createCancellationPolicy(
            @Valid @RequestBody CreateCancellationPolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return pricingConfigService.createCancellationPolicy(request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/cancellation-policies/{id}/approve")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve a cancellation policy awaiting second Super Admin approval")
    public CancellationPolicyResponse approveCancellationPolicy(
            @PathVariable UUID id,
            @Valid @RequestBody ApprovePolicyRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return pricingConfigService.approveCancellationPolicy(id, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/resolve-preview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "Preview resolved commercial snapshot (commission, visit fee, cancellations) at a timestamp")
    public ResolvedCommercialSnapshot resolvePreview(
            @RequestParam UUID serviceId,
            @RequestParam(required = false) UUID areaId,
            @RequestParam(required = false) UUID technicianId,
            @RequestParam(defaultValue = "false") boolean repeatBooking,
            @RequestParam(required = false) Instant atTime) {
        Instant targetTime = atTime != null ? atTime : Instant.now(clock);
        return commercialPolicyResolver.resolve(serviceId, areaId, technicianId, repeatBooking, targetTime);
    }

    private String resolveIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
