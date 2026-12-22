package com.quickfix.dispatch.web;

import com.quickfix.dispatch.application.DispatchEngineService;
import com.quickfix.dispatch.web.dto.JobStatusUpdateRequest;
import com.quickfix.dispatch.web.dto.OfferDeclineRequest;
import com.quickfix.dispatch.web.dto.TechnicianJobCancelRequest;
import com.quickfix.dispatch.web.dto.TechnicianJobDto;
import com.quickfix.dispatch.web.dto.TechnicianOfferDto;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.technician.api.TechnicianCancellationResultDto;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Technician portal offers and active job endpoints (Plan V2.0 Section 12.1).
 * Strictly enforces TECHNICIAN role and record-level ownership on every operation.
 */
@RestController
@Tag(name = "Technician Offers & Jobs", description = "Technician dispatch offer responses and travel status updates")
@SecurityRequirement(name = "technicianCookieAuth")
public class TechnicianDispatchController {

    private final DispatchEngineService dispatchEngineService;

    public TechnicianDispatchController(DispatchEngineService dispatchEngineService) {
        this.dispatchEngineService = dispatchEngineService;
    }

    @GetMapping("/api/technician/me/offers")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "List active pending offers for the signed-in technician (locality only before acceptance)")
    public List<TechnicianOfferDto> listMyOffers(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return dispatchEngineService.listPendingOffersForTechnician(principal.userId());
    }

    @PostMapping("/api/offers/{id}/accept")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Atomically accept a pending dispatch offer; reveals full address only to the winner")
    public TechnicianJobDto acceptOffer(
            @PathVariable UUID id, @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return dispatchEngineService.acceptOffer(id, principal.userId(), "PORTAL");
    }

    @PostMapping("/api/offers/{id}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Decline a pending dispatch offer")
    public void declineOffer(
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) OfferDeclineRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        String reason = request != null ? request.reason() : null;
        dispatchEngineService.declineOffer(id, principal.userId(), reason, "PORTAL");
    }

    @GetMapping("/api/technician/me/jobs")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "List current and historical jobs assigned to the signed-in technician")
    public List<TechnicianJobDto> listMyJobs(@AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return dispatchEngineService.listJobsForTechnician(principal.userId());
    }

    @PostMapping("/api/jobs/{id}/status")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Update assigned job travel status (EN_ROUTE or ARRIVED)")
    public TechnicianJobDto updateJobStatus(
            @PathVariable UUID id,
            @Valid @RequestBody JobStatusUpdateRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return dispatchEngineService.updateTechnicianJobStatus(
                id, principal.userId(), request.status(), httpRequest.getRemoteAddr());
    }

    @PostMapping("/api/jobs/{id}/cancel")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Cancel an assigned job (triggers REASSIGNING and records reliability history)")
    public TechnicianCancellationResultDto cancelAssignedJob(
            @PathVariable UUID id,
            @Valid @RequestBody TechnicianJobCancelRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest) {
        return dispatchEngineService.cancelAssignedJobByTechnician(
                id, principal.userId(), request.reason(), httpRequest.getRemoteAddr());
    }
}
