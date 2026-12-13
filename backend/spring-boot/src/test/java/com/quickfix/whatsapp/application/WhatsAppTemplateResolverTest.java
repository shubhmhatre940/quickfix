package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.quickfix.whatsapp.api.WhatsAppTemplateKey;
import com.quickfix.whatsapp.api.WhatsAppTemplateResolver;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class WhatsAppTemplateResolverTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfig.class, ConfigurableWhatsAppTemplateResolver.class);

    @Test
    void bindsAllTemplateNamesFromConfigurationAndAllowsRenamingWithoutCodeChange() {
        contextRunner
                .withPropertyValues(
                        "quickfix.whatsapp.templates.default-language=hi",
                        "quickfix.whatsapp.templates.booking-confirmed=qf_booking_confirmed_v2",
                        "quickfix.whatsapp.templates.booking-scheduled-reminder=booking_scheduled_reminder",
                        "quickfix.whatsapp.templates.technician-offer-alert=technician_offer_alert",
                        "quickfix.whatsapp.templates.technician-assigned-tracking=tech_assigned_v3",
                        "quickfix.whatsapp.templates.arrival-otp-verification=arrival_otp_verification",
                        "quickfix.whatsapp.templates.quote-approval-request=quote_approval_request",
                        "quickfix.whatsapp.templates.job-completion-confirmation=job_completion_confirmation",
                        "quickfix.whatsapp.templates.payment-confirmation-request=payment_confirmation_request",
                        "quickfix.whatsapp.templates.booking-followup-reminder=booking_followup_reminder",
                        "quickfix.whatsapp.templates.weekly-commission-statement=weekly_commission_statement",
                        "quickfix.whatsapp.templates.weekly-commission-reminder=weekly_commission_reminder")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    WhatsAppTemplateResolver resolver = context.getBean(WhatsAppTemplateResolver.class);

                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.BOOKING_CONFIRMED))
                            .isEqualTo("qf_booking_confirmed_v2");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.TECHNICIAN_ASSIGNED_TRACKING))
                            .isEqualTo("tech_assigned_v3");
                    assertThat(resolver.allConfiguredTemplates()).hasSize(WhatsAppTemplateKey.values().length);
                    for (Map.Entry<WhatsAppTemplateKey, String> entry :
                            resolver.allConfiguredTemplates().entrySet()) {
                        assertThat(entry.getValue()).matches(WhatsAppTemplateProperties.TEMPLATE_NAME_REGEX);
                    }

                    assertThat(resolver.resolveLanguageCode("en")).isEqualTo("en");
                    assertThat(resolver.resolveLanguageCode("mr-IN")).isEqualTo("mr");
                    assertThat(resolver.resolveLanguageCode("HI_IN")).isEqualTo("hi");
                    assertThat(resolver.resolveLanguageCode("fr")).isEqualTo("hi");
                    assertThat(resolver.resolveLanguageCode(null)).isEqualTo("hi");
                });
    }

    @Test
    void rejectsInvalidMetaTemplateNamesAndUnsupportedDefaultLanguage() {
        WhatsAppTemplateProperties invalid = new WhatsAppTemplateProperties(
                "fr",
                "Booking-Confirmed",
                "booking scheduled",
                "TECHNICIAN_OFFER",
                "",
                "123_starts_with_digit",
                "quote_approval_request",
                "job_completion_confirmation",
                "payment_confirmation_request",
                "booking_followup_reminder",
                "weekly_commission_statement",
                "weekly_commission_reminder");

        var violations = validator.validate(invalid);
        assertThat(violations).hasSizeGreaterThanOrEqualTo(6);
    }

    @Test
    void loadsAllElevenDefaultTemplateNamesFromApplicationYml() {
        contextRunner
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    WhatsAppTemplateResolver resolver = context.getBean(WhatsAppTemplateResolver.class);

                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.BOOKING_CONFIRMED))
                            .isEqualTo("booking_confirmed");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.BOOKING_SCHEDULED_REMINDER))
                            .isEqualTo("booking_scheduled_reminder");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.TECHNICIAN_OFFER_ALERT))
                            .isEqualTo("technician_offer_alert");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.TECHNICIAN_ASSIGNED_TRACKING))
                            .isEqualTo("technician_assigned_tracking");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.ARRIVAL_OTP_VERIFICATION))
                            .isEqualTo("arrival_otp_verification");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.QUOTE_APPROVAL_REQUEST))
                            .isEqualTo("quote_approval_request");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.JOB_COMPLETION_CONFIRMATION))
                            .isEqualTo("job_completion_confirmation");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.PAYMENT_CONFIRMATION_REQUEST))
                            .isEqualTo("payment_confirmation_request");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.BOOKING_FOLLOWUP_REMINDER))
                            .isEqualTo("booking_followup_reminder");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.WEEKLY_COMMISSION_STATEMENT))
                            .isEqualTo("weekly_commission_statement");
                    assertThat(resolver.resolveTemplateName(WhatsAppTemplateKey.WEEKLY_COMMISSION_REMINDER))
                            .isEqualTo("weekly_commission_reminder");
                    assertThat(resolver.resolveLanguageCode(null)).isEqualTo("en");
                });
    }

    @Configuration
    @EnableConfigurationProperties(WhatsAppTemplateProperties.class)
    static class TestConfig {}
}
