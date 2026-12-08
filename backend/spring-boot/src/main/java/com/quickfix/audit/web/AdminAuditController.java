package com.quickfix.audit.web;

import com.quickfix.audit.api.AuditLogView;
import com.quickfix.audit.api.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/audit")
@Tag(name = "Admin Audit", description = "Immutable audit trail endpoints restricted to Super Admin")
@SecurityRequirement(name = "adminCookieAuth")
public class AdminAuditController {

    private final AuditService auditService;

    public AdminAuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/logs")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "List recent immutable audit log entries")
    public List<AuditLogView> listRecentLogs(@RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return auditService.findRecent(limit);
    }
}
