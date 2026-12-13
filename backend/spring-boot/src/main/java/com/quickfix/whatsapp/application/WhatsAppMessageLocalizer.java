package com.quickfix.whatsapp.application;

import com.quickfix.whatsapp.api.WhatsAppTemplateResolver;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.stereotype.Component;

/**
 * Loads English, Hindi, and Marathi WhatsApp bot copy from UTF-8 message bundles.
 */
@Component
public class WhatsAppMessageLocalizer {

    private final ResourceBundleMessageSource messageSource;
    private final WhatsAppTemplateResolver templateResolver;

    public WhatsAppMessageLocalizer(WhatsAppTemplateResolver templateResolver) {
        this.templateResolver = templateResolver;
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/whatsapp");
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        source.setFallbackToSystemLocale(false);
        source.setUseCodeAsDefaultMessage(true);
        this.messageSource = source;
    }

    public String get(String languageCode, String key, Object... args) {
        String lang = templateResolver.resolveLanguageCode(languageCode);
        return messageSource.getMessage(key, args, Locale.forLanguageTag(lang));
    }
}
