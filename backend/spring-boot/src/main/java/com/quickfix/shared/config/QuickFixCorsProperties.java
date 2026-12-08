package com.quickfix.shared.config;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.cors")
public record QuickFixCorsProperties(
        @NotBlank(message = "CORS_ADMIN_DASHBOARD_ORIGIN must be set") String adminDashboardOrigin,
        @NotBlank(message = "CORS_TECHNICIAN_PORTAL_ORIGIN must be set") String technicianPortalOrigin,
        @NotBlank(message = "CORS_CUSTOMER_TRACKING_ORIGIN must be set") String customerTrackingOrigin) {

    public List<String> allowedOrigins() {
        return List.of(adminDashboardOrigin, technicianPortalOrigin, customerTrackingOrigin);
    }
}
