package com.quickfix.shared.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.storage")
public record QuickFixStorageProperties(
        @NotBlank String localRoot, @Min(1024) @Max(20_971_520) long maxFileSizeBytes) {}
