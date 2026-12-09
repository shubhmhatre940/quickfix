package com.quickfix.catalogue.web;

import com.quickfix.catalogue.application.CatalogueService;
import com.quickfix.catalogue.web.dto.CatalogueActionResponse;
import com.quickfix.catalogue.web.dto.CategoryResponse;
import com.quickfix.catalogue.web.dto.CreateCategoryRequest;
import com.quickfix.catalogue.web.dto.CreateIssueTypeRequest;
import com.quickfix.catalogue.web.dto.CreateServiceAreaRequest;
import com.quickfix.catalogue.web.dto.CreateServiceRequest;
import com.quickfix.catalogue.web.dto.IssueTypeResponse;
import com.quickfix.catalogue.web.dto.LocalisedLabelResponse;
import com.quickfix.catalogue.web.dto.ServiceAreaResponse;
import com.quickfix.catalogue.web.dto.ServiceResponse;
import com.quickfix.catalogue.web.dto.UpdateCategoryRequest;
import com.quickfix.catalogue.web.dto.UpdateIssueTypeRequest;
import com.quickfix.catalogue.web.dto.UpdateServiceAreaRequest;
import com.quickfix.catalogue.web.dto.UpdateServiceRequest;
import com.quickfix.catalogue.web.dto.UpdateTranslationReviewRequest;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/catalog")
@Tag(name = "Admin Service Catalogue", description = "Dynamic service categories, services, issues, labels, and areas")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminCatalogueController {

    private final CatalogueService catalogueService;

    public AdminCatalogueController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List all service categories with EN/HI/MR labels and review badges")
    public List<CategoryResponse> listCategories() {
        return catalogueService.listCategories();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Create a new service category")
    public CategoryResponse createCategory(
            @Valid @RequestBody CreateCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.createCategory(request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/categories/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Update a service category and its localised labels")
    public CategoryResponse updateCategory(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.updateCategory(id, request, principal, resolveIp(httpRequest));
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Deactivate a service category (preserves catalogue history)")
    public CatalogueActionResponse deactivateCategory(
            @PathVariable UUID id,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.deactivateCategory(id, reason, principal, resolveIp(httpRequest));
    }

    @GetMapping("/services")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List services with localised labels and nested issue types")
    public List<ServiceResponse> listServices(@RequestParam(required = false) UUID categoryId) {
        return catalogueService.listServices(categoryId);
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Create a dynamic sub-service under a category")
    public ServiceResponse createService(
            @Valid @RequestBody CreateServiceRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.createService(request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/services/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Update a sub-service and its localised labels")
    public ServiceResponse updateService(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateServiceRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.updateService(id, request, principal, resolveIp(httpRequest));
    }

    @DeleteMapping("/services/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Deactivate a service; never hard-deletes services referenced by history")
    public CatalogueActionResponse deactivateService(
            @PathVariable UUID id,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.deactivateService(id, reason, principal, resolveIp(httpRequest));
    }

    @PostMapping("/services/{serviceId}/issues")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Add an issue type under a service")
    public IssueTypeResponse createIssueType(
            @PathVariable UUID serviceId,
            @Valid @RequestBody CreateIssueTypeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.createIssueType(serviceId, request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/issues/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Update an issue type and its localised labels")
    public IssueTypeResponse updateIssueType(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateIssueTypeRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.updateIssueType(id, request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/translations/{labelId}/review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Update translation review status (NEEDS_REVIEW / REVIEWED)")
    public LocalisedLabelResponse updateTranslationReview(
            @PathVariable UUID labelId,
            @Valid @RequestBody UpdateTranslationReviewRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.updateTranslationReviewStatus(labelId, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/areas")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List configured hyperlocal service areas")
    public List<ServiceAreaResponse> listAreas() {
        return catalogueService.listServiceAreas();
    }

    @PostMapping("/areas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Create a service area with pincode, timezone, and optional PostGIS centroid")
    public ServiceAreaResponse createArea(
            @Valid @RequestBody CreateServiceAreaRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.createServiceArea(request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/areas/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Update a service area")
    public ServiceAreaResponse updateArea(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateServiceAreaRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return catalogueService.updateServiceArea(id, request, principal, resolveIp(httpRequest));
    }

    private String resolveIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
