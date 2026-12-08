package com.quickfix.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class FailFastConfigurationTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsMissingOrWeakSecrets() {
        QuickFixSecurityProperties invalid = new QuickFixSecurityProperties("short", "", "", true, "Invalid");
        var violations = validator.validate(invalid);
        assertThat(violations).hasSizeGreaterThanOrEqualTo(4);
    }

    @Test
    void rejectsMissingCorsOrigins() {
        QuickFixCorsProperties invalid = new QuickFixCorsProperties("", " ", null);
        var violations = validator.validate(invalid);
        assertThat(violations).hasSize(3);
    }
}
