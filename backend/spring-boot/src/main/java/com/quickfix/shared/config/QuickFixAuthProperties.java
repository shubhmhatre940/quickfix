package com.quickfix.shared.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.auth")
public record QuickFixAuthProperties(
        @Min(1) @Max(60) int adminAccessTokenMinutes,
        @Min(1) @Max(168) int adminRefreshTokenHours,
        @Min(1) @Max(60) int technicianAccessTokenMinutes,
        @Min(1) @Max(30) int technicianRefreshTokenDays,
        @Min(3) @Max(20) int maxFailedLoginAttempts,
        @Min(1) @Max(1440) int lockoutDurationMinutes,
        @Min(1) @Max(1000) int loginRateLimitMaxRequests,
        @Min(1) @Max(3600) int loginRateLimitWindowSeconds,
        @NotBlank String totpIssuer,
        boolean devSeedEnabled,
        String devSeedAdminEmail,
        String devSeedAdminPassword,
        String devSeedAdminTotpSecret,
        String devSeedTechPhone,
        String devSeedTechPassword) {}
