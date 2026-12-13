package com.quickfix.whatsapp.api;

import java.util.Map;

/**
 * Public contract for resolving configured Meta WhatsApp template names and supported
 * language codes without hardcoding provider template names in domain or application code.
 */
public interface WhatsAppTemplateResolver {

    /**
     * Returns the configured Meta WhatsApp template name for the given logical event key.
     */
    String resolveTemplateName(WhatsAppTemplateKey key);

    /**
     * Resolves a preferred customer/technician language code to a supported WhatsApp template
     * language ({@code en}, {@code hi}, or {@code mr}), falling back to the configured default.
     */
    String resolveLanguageCode(String preferredLanguage);

    /**
     * Returns an unmodifiable view of all configured logical keys and their resolved template names.
     */
    Map<WhatsAppTemplateKey, String> allConfiguredTemplates();
}
