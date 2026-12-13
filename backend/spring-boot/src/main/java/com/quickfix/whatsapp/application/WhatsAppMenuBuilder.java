package com.quickfix.whatsapp.application;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Builds Meta-compliant dynamic menus strictly respecting {@link WhatsAppMenuLimitsProperties}:
 * - Up to {@code maxReplyButtons} (3): reply buttons.
 * - Larger menus: interactive list message with automatic {@code Previous}/{@code Next} pagination
 *   whenever total items exceed {@code maxListRowsPerMessage} (10).
 */
@Component
public class WhatsAppMenuBuilder {

    public static final String PREV_PAGE_ID = "nav_page_prev";
    public static final String NEXT_PAGE_ID = "nav_page_next";

    private final WhatsAppMenuLimitsProperties limits;

    public WhatsAppMenuBuilder(WhatsAppMenuLimitsProperties limits) {
        this.limits = limits;
    }

    public record MenuChoice(String id, String title, String description) {}

    public OutboundWhatsAppPayload buildMenu(
            String bodyPrompt,
            String listButtonLabel,
            String listSectionTitle,
            List<MenuChoice> allChoices,
            int requestedPage,
            String prevLabel,
            String nextLabel,
            String languageCode) {
        if (allChoices == null || allChoices.isEmpty()) {
            return OutboundWhatsAppPayload.text(bodyPrompt, languageCode);
        }

        if (allChoices.size() <= limits.maxReplyButtons()) {
            List<OutboundWhatsAppPayload.InteractiveOption> buttons = allChoices.stream()
                    .map(c -> new OutboundWhatsAppPayload.InteractiveOption(
                            c.id(), truncate(c.title(), limits.maxButtonTitleLength()), null))
                    .toList();
            return OutboundWhatsAppPayload.replyButtons(bodyPrompt, buttons, languageCode);
        }

        int maxRows = limits.maxListRowsPerMessage();
        if (allChoices.size() <= maxRows) {
            List<OutboundWhatsAppPayload.InteractiveOption> rows = allChoices.stream()
                    .map(c -> new OutboundWhatsAppPayload.InteractiveOption(
                            c.id(),
                            truncate(c.title(), limits.maxListRowTitleLength()),
                            truncateNullable(c.description(), limits.maxListRowDescriptionLength())))
                    .toList();
            return OutboundWhatsAppPayload.list(
                    bodyPrompt,
                    truncate(listButtonLabel, limits.maxButtonTitleLength()),
                    truncate(listSectionTitle, limits.maxListRowTitleLength()),
                    rows,
                    languageCode);
        }

        // Paginate automatically while reserving up to 2 rows for Previous/Next navigation
        int pageSize = Math.max(1, maxRows - 2);
        int totalPages = (int) Math.ceil((double) allChoices.size() / pageSize);
        int safePage = Math.max(0, Math.min(requestedPage, totalPages - 1));
        int fromIdx = safePage * pageSize;
        int toIdx = Math.min(allChoices.size(), fromIdx + pageSize);

        List<OutboundWhatsAppPayload.InteractiveOption> rows = new ArrayList<>();
        for (int i = fromIdx; i < toIdx; i++) {
            MenuChoice c = allChoices.get(i);
            rows.add(new OutboundWhatsAppPayload.InteractiveOption(
                    c.id(),
                    truncate(c.title(), limits.maxListRowTitleLength()),
                    truncateNullable(c.description(), limits.maxListRowDescriptionLength())));
        }
        if (safePage > 0) {
            rows.add(new OutboundWhatsAppPayload.InteractiveOption(
                    PREV_PAGE_ID, truncate(prevLabel, limits.maxListRowTitleLength()), null));
        }
        if (safePage < totalPages - 1) {
            rows.add(new OutboundWhatsAppPayload.InteractiveOption(
                    NEXT_PAGE_ID, truncate(nextLabel, limits.maxListRowTitleLength()), null));
        }

        String paginatedPrompt = bodyPrompt + " (" + (safePage + 1) + "/" + totalPages + ")";
        return OutboundWhatsAppPayload.list(
                paginatedPrompt,
                truncate(listButtonLabel, limits.maxButtonTitleLength()),
                truncate(listSectionTitle, limits.maxListRowTitleLength()),
                rows,
                languageCode);
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, Math.max(1, maxLen - 1)) + "…";
    }

    private String truncateNullable(String text, int maxLen) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return truncate(text, maxLen);
    }
}
