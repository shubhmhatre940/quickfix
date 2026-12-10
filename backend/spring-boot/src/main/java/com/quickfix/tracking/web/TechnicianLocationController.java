package com.quickfix.tracking.web;

import com.quickfix.presence.api.PresenceSessionView;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.tracking.api.LocationIngestionResultDto;
import com.quickfix.tracking.application.LocationIngestionService;
import com.quickfix.tracking.web.dto.LocationIssueRequest;
import com.quickfix.tracking.web.dto.LocationUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/technician/me")
@Tag(
        name = "Technician Live Location Ingestion",
        description = "Authenticated browser GPS ingestion, validation, throttling, and permission-issue reporting")
@SecurityRequirement(name = "technicianCookieAuth")
public class TechnicianLocationController {

    private final LocationIngestionService locationIngestionService;

    public TechnicianLocationController(LocationIngestionService locationIngestionService) {
        this.locationIngestionService = locationIngestionService;
    }

    @PostMapping("/location")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Ingest an authenticated technician GPS fix with accuracy, timestamp, and throttle checks")
    public LocationIngestionResultDto reportLocation(
            @Valid @RequestBody LocationUpdateRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return locationIngestionService.ingestLocation(principal.userId(), request);
    }

    @PostMapping("/location/status")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Report browser PERMISSION_DENIED or GPS_UNAVAILABLE status")
    public PresenceSessionView reportLocationIssue(
            @Valid @RequestBody LocationIssueRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return locationIngestionService.reportLocationIssue(principal.userId(), request);
    }
}
