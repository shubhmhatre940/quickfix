package com.quickfix.admin.web;

import com.quickfix.admin.application.LocalPilotTechniciansSeeder;
import com.quickfix.admin.web.dto.SeededPilotTechnicianDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local/test-only endpoint that provisions 6 synthetic approved, online technicians around
 * Azad Nagar, Andheri West (19.1330, 72.8295) for Phase 5 dispatch & live-map testing.
 * Strictly forbidden in staging and production profiles.
 */
@RestController
@Profile({"local", "test"})
@RequestMapping("/api/admin/dev")
@Tag(name = "Local Dev Tools", description = "Local/test-only diagnostic endpoints (disabled in staging/production)")
@SecurityRequirement(name = "adminCookieAuth")
public class LocalDevPilotSeedController {

    private final LocalPilotTechniciansSeeder seeder;

    public LocalDevPilotSeedController(LocalPilotTechniciansSeeder seeder) {
        this.seeder = seeder;
    }

    @PostMapping("/seed-pilot-technicians")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','OPERATIONS_ADMIN')")
    @Operation(summary = "Seed 6 synthetic approved online test technicians around Azad Nagar (local/test only)")
    public List<SeededPilotTechnicianDto> seedPilotTechnicians() {
        return seeder.seedSixPilotTechnicians();
    }
}
