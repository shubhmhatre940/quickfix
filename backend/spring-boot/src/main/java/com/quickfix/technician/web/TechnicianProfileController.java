package com.quickfix.technician.web;

import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.technician.api.DocumentType;
import com.quickfix.technician.application.TechnicianService;
import com.quickfix.technician.web.dto.AcceptTermsRequest;
import com.quickfix.technician.web.dto.CreateSupportTicketRequest;
import com.quickfix.technician.web.dto.SupportTicketResponse;
import com.quickfix.technician.web.dto.TechnicianCatalogOptionsResponse;
import com.quickfix.technician.web.dto.TechnicianDocumentResponse;
import com.quickfix.technician.web.dto.TechnicianProfileResponse;
import com.quickfix.technician.web.dto.TermsAcceptanceResponse;
import com.quickfix.technician.web.dto.UpdateTechnicianProfileRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/technician")
@Tag(
        name = "Technician Profile & Onboarding",
        description = "Technician profile, skills, service areas, terms acceptance, private documents, and support")
@SecurityRequirement(name = "technicianCookieAuth")
public class TechnicianProfileController {

    private final TechnicianService technicianService;

    public TechnicianProfileController(TechnicianService technicianService) {
        this.technicianService = technicianService;
    }

    @GetMapping("/me/profile")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Return the signed-in technician profile, skills, areas, documents, terms, and eligibility")
    public TechnicianProfileResponse getOwnProfile(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return technicianService.getOwnProfile(principal.userId());
    }

    @PatchMapping("/me/profile")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Update permitted technician profile details, skills, and operating service areas")
    public TechnicianProfileResponse updateOwnProfile(
            @Valid @RequestBody UpdateTechnicianProfileRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return technicianService.updateOwnProfile(principal.userId(), request, principal, resolveIp(httpRequest));
    }

    @PostMapping("/me/terms/accept")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Record technician acceptance of the current versioned platform agreement")
    public TermsAcceptanceResponse acceptTerms(
            @Valid @RequestBody AcceptTermsRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return technicianService.acceptTerms(
                principal.userId(), request, principal, resolveIp(httpRequest), httpRequest.getHeader("User-Agent"));
    }

    @PostMapping(value = "/me/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Upload an identity or skill verification document to private object storage")
    public TechnicianDocumentResponse uploadDocument(
            @RequestParam("documentType") DocumentType documentType,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "File upload is required");
        }
        try {
            return technicianService.uploadDocument(
                    principal.userId(),
                    documentType,
                    file.getOriginalFilename(),
                    file.getContentType(),
                    file.getBytes(),
                    principal,
                    resolveIp(httpRequest));
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FILE_READ_FAILED", "Unable to read uploaded file");
        }
    }

    @GetMapping("/me/documents")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "List the signed-in technician's uploaded document references and review statuses")
    public List<TechnicianDocumentResponse> listOwnDocuments(
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return technicianService.listOwnDocuments(principal.userId());
    }

    @GetMapping("/catalog/options")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Return active catalogue services and service areas for technician profile selection")
    public TechnicianCatalogOptionsResponse catalogOptions() {
        return technicianService.getCatalogOptions();
    }

    @GetMapping("/me/support")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "List support issues reported by the signed-in technician")
    public List<SupportTicketResponse> listSupportTickets(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return technicianService.listOwnSupportTickets(principal.userId());
    }

    @PostMapping("/me/support")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Report a location, safety, dispute, or availability issue")
    public SupportTicketResponse submitSupportTicket(
            @Valid @RequestBody CreateSupportTicketRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return technicianService.submitSupportTicket(principal.userId(), request, principal, resolveIp(httpRequest));
    }

    private String resolveIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
