package com.quickfix.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SensitiveDataRedactorTest {

    @Test
    void redactsPhoneNumbersUpiEmailsGpsAndCredentials() {
        String raw = "User +919820123456 mobile 9820123456 paid via tech@okaxis email admin@quickfix.in "
                + "lat=19.12945 lon=72.83621 password=SuperSecret123 totp=123456 utr=432198765432 "
                + "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abcDEF1234567890";

        String redacted = SensitiveDataRedactor.redact(raw);

        assertThat(redacted).doesNotContain("9820123456");
        assertThat(redacted).doesNotContain("tech@okaxis");
        assertThat(redacted).doesNotContain("admin@quickfix.in");
        assertThat(redacted).doesNotContain("19.12945");
        assertThat(redacted).doesNotContain("72.83621");
        assertThat(redacted).doesNotContain("SuperSecret123");
        assertThat(redacted).doesNotContain("123456");
        assertThat(redacted).doesNotContain("432198765432");
        assertThat(redacted).doesNotContain("eyJhbGciOiJIUzI1NiJ9");
        assertThat(redacted).contains("[REDACTED]");
    }
}
