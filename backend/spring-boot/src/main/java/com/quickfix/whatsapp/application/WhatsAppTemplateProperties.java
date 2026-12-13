package com.quickfix.whatsapp.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.whatsapp.templates")
public record WhatsAppTemplateProperties(
        @NotBlank @Pattern(regexp = "^(en|hi|mr)$", message = "WHATSAPP_DEFAULT_LANGUAGE must be en, hi, or mr")
                String defaultLanguage,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String bookingConfirmed,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String bookingScheduledReminder,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String technicianOfferAlert,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String technicianAssignedTracking,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String arrivalOtpVerification,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String quoteApprovalRequest,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String jobCompletionConfirmation,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String paymentConfirmationRequest,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String bookingFollowupReminder,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String weeklyCommissionStatement,
        @NotBlank @Pattern(regexp = TEMPLATE_NAME_REGEX, message = TEMPLATE_NAME_MSG) String weeklyCommissionReminder) {

    public static final String TEMPLATE_NAME_REGEX = "^[a-z][a-z0-9_]{1,511}$";
    public static final String TEMPLATE_NAME_MSG =
            "WhatsApp template name must start with a lowercase letter and use only a-z, 0-9, and _";
}
