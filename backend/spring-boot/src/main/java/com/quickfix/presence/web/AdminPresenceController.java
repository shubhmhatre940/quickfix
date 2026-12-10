package com.quickfix.presence.web;

import com.quickfix.presence.application.PresenceService;
import com.quickfix.presence.web.dto.AdminTechnicianPresenceView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/technicians")
@Tag(
        name = "Admin Technician Presence",
        description = "Authorised operational view of technician presence and GPS freshness")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminPresenceController {

    private final PresenceService presenceService;

    public AdminPresenceController(PresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @GetMapping("/presence")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN','SUPPORT_AGENT')")
    @Operation(summary = "List technician presence statuses with explicit LIVE/DEGRADED/STALE freshness")
    public List<AdminTechnicianPresenceView> listPresence() {
        return presenceService.listPresenceForAdmin();
    }
}
