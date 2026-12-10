package com.quickfix.technician.web;

import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import com.quickfix.technician.application.TechnicianService;
import com.quickfix.technician.web.dto.AdminTechnicianSummaryResponse;
import com.quickfix.technician.web.dto.CreateTechnicianAccountRequest;
import com.quickfix.technician.web.dto.DownloadedDocument;
import com.quickfix.technician.web.dto.ReviewDocumentRequest;
import com.quickfix.technician.web.dto.TechnicianDocumentResponse;
import com.quickfix.technician.web.dto.TechnicianProfileResponse;
import com.quickfix.technician.web.dto.TechnicianSkillResponse;
import com.quickfix.technician.web.dto.UpdateTechnicianVerificationRequest;
import com.quickfix.technician.web.dto.VerifySkillRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/admin/technicians")
@Tag(
        name = "Admin Technician Verification",
        description =
                "Technician onboarding, verification status workflow, skill approval, and audited document access")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminTechnicianController {

    private final TechnicianService technicianService;

    public AdminTechnicianController(TechnicianService technicianService) {
        this.technicianService = technicianService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT','READ_ONLY_ANALYST')")
    @Operation(summary = "List technicians with verification status, skills, areas, and document counts")
    public List<AdminTechnicianSummaryResponse> listTechnicians(
            @RequestParam(required = false) TechnicianVerificationStatus status) {
        return technicianService.listTechniciansForAdmin(status);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','FINANCE_ADMIN','SUPPORT_AGENT')")
    @Operation(summary = "Inspect full technician verification profile, skills, areas, terms, and document metadata")
    public TechnicianProfileResponse getTechnician(@PathVariable UUID id) {
        return technicianService.getTechnicianDetailForAdmin(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Provision a new technician login account and PENDING verification profile")
    public TechnicianProfileResponse createTechnician(
            @Valid @RequestBody CreateTechnicianAccountRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return technicianService.createTechnicianAccountByAdmin(request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/{id}/verification")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(
            summary = "Update technician verification status (PENDING, APPROVED, REJECTED, SUSPENDED) with audit log")
    public TechnicianProfileResponse updateVerification(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTechnicianVerificationRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return technicianService.updateVerificationStatus(id, request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/{id}/skills/{skillId}/verify")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Mark a technician's skill verified or unverified")
    public TechnicianSkillResponse verifySkill(
            @PathVariable UUID id,
            @PathVariable UUID skillId,
            @Valid @RequestBody VerifySkillRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return technicianService.verifySkill(id, skillId, request, principal, resolveIp(httpRequest));
    }

    @PatchMapping("/{id}/documents/{docId}/review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Approve or reject a technician's private document")
    public TechnicianDocumentResponse reviewDocument(
            @PathVariable UUID id,
            @PathVariable UUID docId,
            @Valid @RequestBody ReviewDocumentRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return technicianService.reviewDocument(id, docId, request, principal, resolveIp(httpRequest));
    }

    @GetMapping("/{id}/documents/{docId}/download")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','SUPPORT_AGENT')")
    @Operation(summary = "Download a private technician verification document (every access is audit logged)")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable UUID id,
            @PathVariable UUID docId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        DownloadedDocument doc =
                technicianService.downloadDocumentForAdmin(id, docId, principal, resolveIp(httpRequest));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(doc.contentType()));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(doc.filename()).build());
        headers.setCacheControl("no-store, private");
        return ResponseEntity.ok().headers(headers).body(doc.bytes());
    }

    private String resolveIp(HttpServletRequest request) {
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
