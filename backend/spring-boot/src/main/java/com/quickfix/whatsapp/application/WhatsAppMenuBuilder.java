package com.quickfix.whatsapp.application;

import com.quickfix.whatsapp.domain.OutboxMessageKind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Builds Meta-compliant dynamic menus strictly respecting {@link WhatsAppMenuLimitsProperties}:
 * - Up to {@code maxReplyButtons} (3): reply buttons (titles shortened cleanly to 20 chars, unique).
 * - Larger menus: interactive list message with automatic {@code Previous}/{@code Next} pagination
 *   whenever total items exceed {@code maxListRowsPerMessage} (10). When a list row title exceeds
 *   24 chars, it is shortened cleanly at a word boundary and the full name is placed in the row
 *   description (up to 72 chars) while keeping the row ID completely unchanged.
 */
@Component
public class WhatsAppMenuBuilder {

    public static final String PREV_PAGE_ID = "nav_page_prev";
    public static final String NEXT_PAGE_ID = "nav_page_next";

    private static final String ELLIPSIS = "…";
    private static final char DEVANAGARI_VIRAMA = '\u094D';
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Set<String> DANGLING_CONNECTORS = Set.of(
            "and", "or", "of", "the", "for", "in", "to", "with", "on", "a", "an", "और", "या", "की", "के", "का", "में",
            "से", "आणि", "किंवा", "चा", "ची", "चे");

    private final WhatsAppMenuLimitsProperties limits;

    public WhatsAppMenuBuilder(WhatsAppMenuLimitsProperties limits) {
        this.limits = limits;
    }

    public record MenuChoice(String id, String title, String description) {}

    public OutboundWhatsAppPayload buildText(String text, String languageCode) {
        String safeBody = shortenBodyPreservingNewlines(nonBlankOrDefault(text, "Message"), limits.maxListBodyLength());
        OutboundWhatsAppPayload payload = OutboundWhatsAppPayload.text(safeBody, languageCode);
        validateMetaCompliance(payload);
        return payload;
    }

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
            return buildText(nonBlankOrDefault(bodyPrompt, "Options"), languageCode);
        }

        if (allChoices.size() <= limits.maxReplyButtons()) {
            List<OutboundWhatsAppPayload.InteractiveOption> rawButtons = allChoices.stream()
                    .map(c -> new OutboundWhatsAppPayload.InteractiveOption(
                            c.id(),
                            shortenSafely(nonBlankOrDefault(c.title(), c.id()), limits.maxButtonTitleLength()),
                            null))
                    .toList();
            List<OutboundWhatsAppPayload.InteractiveOption> uniqueButtons =
                    ensureUniqueTitles(rawButtons, limits.maxButtonTitleLength());
            String safeBody = shortenBodyPreservingNewlines(
                    nonBlankOrDefault(bodyPrompt, "Choose an option"), limits.maxReplyButtonBodyLength());
            OutboundWhatsAppPayload payload =
                    OutboundWhatsAppPayload.replyButtons(safeBody, uniqueButtons, languageCode);
            validateMetaCompliance(payload);
            return payload;
        }

        int maxRows = limits.maxListRowsPerMessage();
        String safeListButton =
                shortenSafely(nonBlankOrDefault(listButtonLabel, "Select"), limits.maxListButtonTextLength());
        String safeSectionTitle =
                shortenSafely(nonBlankOrDefault(listSectionTitle, "Options"), limits.maxListSectionTitleLength());

        if (allChoices.size() <= maxRows) {
            List<OutboundWhatsAppPayload.InteractiveOption> rows =
                    allChoices.stream().map(this::buildListRow).toList();
            String safeBody = shortenBodyPreservingNewlines(
                    nonBlankOrDefault(bodyPrompt, "Choose an option"), limits.maxListBodyLength());
            OutboundWhatsAppPayload payload =
                    OutboundWhatsAppPayload.list(safeBody, safeListButton, safeSectionTitle, rows, languageCode);
            validateMetaCompliance(payload);
            return payload;
        }

        // Paginate automatically while reserving up to 2 rows for Previous/Next navigation
        int pageSize = Math.max(1, maxRows - 2);
        int totalPages = (int) Math.ceil((double) allChoices.size() / pageSize);
        int safePage = Math.max(0, Math.min(requestedPage, totalPages - 1));
        int fromIdx = safePage * pageSize;
        int toIdx = Math.min(allChoices.size(), fromIdx + pageSize);

        List<OutboundWhatsAppPayload.InteractiveOption> rows = new ArrayList<>();
        for (int i = fromIdx; i < toIdx; i++) {
            rows.add(buildListRow(allChoices.get(i)));
        }
        if (safePage > 0) {
            rows.add(new OutboundWhatsAppPayload.InteractiveOption(
                    PREV_PAGE_ID,
                    shortenSafely(nonBlankOrDefault(prevLabel, "Previous"), limits.maxListRowTitleLength()),
                    null));
        }
        if (safePage < totalPages - 1) {
            rows.add(new OutboundWhatsAppPayload.InteractiveOption(
                    NEXT_PAGE_ID,
                    shortenSafely(nonBlankOrDefault(nextLabel, "Next"), limits.maxListRowTitleLength()),
                    null));
        }

        String pageSuffix = " (" + (safePage + 1) + "/" + totalPages + ")";
        String safePromptBase = shortenBodyPreservingNewlines(
                nonBlankOrDefault(bodyPrompt, "Choose an option"),
                Math.max(1, limits.maxListBodyLength() - pageSuffix.length()));
        OutboundWhatsAppPayload payload = OutboundWhatsAppPayload.list(
                safePromptBase + pageSuffix, safeListButton, safeSectionTitle, rows, languageCode);
        validateMetaCompliance(payload);
        return payload;
    }

    /**
     * Enforces all official Meta WhatsApp Cloud API interactive and text message limits before any
     * message is queued or sent.
     */
    public void validateMetaCompliance(OutboundWhatsAppPayload payload) {
        if (payload == null) {
            throw new IllegalArgumentException("Outbound WhatsApp payload must not be null");
        }
        if (payload.kind() == OutboxMessageKind.REPLY_BUTTONS) {
            validateReplyButtons(payload);
        } else if (payload.kind() == OutboxMessageKind.LIST) {
            validateList(payload);
        } else if (payload.kind() == OutboxMessageKind.TEXT) {
            if (payload.bodyText() == null
                    || payload.bodyText().isBlank()
                    || payload.bodyText().length() > limits.maxListBodyLength()) {
                throw new IllegalArgumentException(
                        "Text message body violates Meta limit (1.." + limits.maxListBodyLength() + ")");
            }
        }
    }

    private void validateReplyButtons(OutboundWhatsAppPayload payload) {
        if (payload.bodyText() == null
                || payload.bodyText().isBlank()
                || payload.bodyText().length() > limits.maxReplyButtonBodyLength()) {
            throw new IllegalArgumentException(
                    "Reply button body text violates Meta limit (1.." + limits.maxReplyButtonBodyLength() + ")");
        }
        List<OutboundWhatsAppPayload.InteractiveOption> buttons = payload.options();
        if (buttons.isEmpty() || buttons.size() > limits.maxReplyButtons()) {
            throw new IllegalArgumentException(
                    "Reply button count violates Meta limit (1.." + limits.maxReplyButtons() + ")");
        }
        Set<String> ids = new HashSet<>();
        Set<String> titles = new HashSet<>();
        for (OutboundWhatsAppPayload.InteractiveOption button : buttons) {
            if (button.id() == null
                    || button.id().isBlank()
                    || button.id().length() > limits.maxReplyButtonIdLength()) {
                throw new IllegalArgumentException("Reply button ID violates Meta limit");
            }
            if (!ids.add(button.id())) {
                throw new IllegalArgumentException("Duplicate reply button ID: " + button.id());
            }
            if (button.title() == null
                    || button.title().isBlank()
                    || button.title().length() > limits.maxButtonTitleLength()) {
                throw new IllegalArgumentException(
                        "Reply button title violates Meta limit (1.." + limits.maxButtonTitleLength() + ")");
            }
            if (!titles.add(button.title())) {
                throw new IllegalArgumentException("Duplicate reply button title: " + button.title());
            }
        }
    }

    private void validateList(OutboundWhatsAppPayload payload) {
        if (payload.bodyText() == null
                || payload.bodyText().isBlank()
                || payload.bodyText().length() > limits.maxListBodyLength()) {
            throw new IllegalArgumentException(
                    "Interactive list body text violates Meta limit (1.." + limits.maxListBodyLength() + ")");
        }
        if (payload.listButtonLabel() == null
                || payload.listButtonLabel().isBlank()
                || payload.listButtonLabel().length() > limits.maxListButtonTextLength()) {
            throw new IllegalArgumentException(
                    "Interactive list button text violates Meta limit (1.." + limits.maxListButtonTextLength() + ")");
        }
        if (payload.listSectionTitle() == null
                || payload.listSectionTitle().isBlank()
                || payload.listSectionTitle().length() > limits.maxListSectionTitleLength()) {
            throw new IllegalArgumentException("Interactive list section title violates Meta limit (1.."
                    + limits.maxListSectionTitleLength()
                    + ")");
        }
        List<OutboundWhatsAppPayload.InteractiveOption> rows = payload.options();
        if (rows.isEmpty() || rows.size() > limits.maxListRowsPerMessage()) {
            throw new IllegalArgumentException(
                    "Interactive list row count violates Meta limit (1.." + limits.maxListRowsPerMessage() + ")");
        }
        Set<String> ids = new HashSet<>();
        for (OutboundWhatsAppPayload.InteractiveOption row : rows) {
            if (row.id() == null || row.id().isBlank() || row.id().length() > limits.maxListRowIdLength()) {
                throw new IllegalArgumentException("Interactive list row ID violates Meta limit");
            }
            if (!ids.add(row.id())) {
                throw new IllegalArgumentException("Duplicate interactive list row ID: " + row.id());
            }
            if (row.title() == null || row.title().isBlank() || row.title().length() > limits.maxListRowTitleLength()) {
                throw new IllegalArgumentException(
                        "Interactive list row title violates Meta limit (1.." + limits.maxListRowTitleLength() + ")");
            }
            if (row.description() != null && row.description().length() > limits.maxListRowDescriptionLength()) {
                throw new IllegalArgumentException("Interactive list row description violates Meta limit (max "
                        + limits.maxListRowDescriptionLength()
                        + ")");
            }
        }
    }

    private OutboundWhatsAppPayload.InteractiveOption buildListRow(MenuChoice choice) {
        String fullTitle = normalizeWhitespace(nonBlankOrDefault(choice.title(), choice.id()));
        String rawDesc = normalizeWhitespace(choice.description());
        int maxTitle = limits.maxListRowTitleLength();
        int maxDesc = limits.maxListRowDescriptionLength();

        if (fullTitle.length() <= maxTitle) {
            String safeDesc = rawDesc.isEmpty() ? null : shortenSafely(rawDesc, maxDesc);
            return new OutboundWhatsAppPayload.InteractiveOption(choice.id(), fullTitle, safeDesc);
        }

        String shortenedTitle = shortenSafely(fullTitle, maxTitle);
        String combinedDesc;
        if (rawDesc.isEmpty()) {
            combinedDesc = fullTitle;
        } else if (rawDesc.startsWith(fullTitle)) {
            combinedDesc = rawDesc;
        } else {
            combinedDesc = fullTitle + " — " + rawDesc;
        }
        return new OutboundWhatsAppPayload.InteractiveOption(
                choice.id(), shortenedTitle, shortenSafely(combinedDesc, maxDesc));
    }

    private List<OutboundWhatsAppPayload.InteractiveOption> ensureUniqueTitles(
            List<OutboundWhatsAppPayload.InteractiveOption> options, int maxLen) {
        List<OutboundWhatsAppPayload.InteractiveOption> result = new ArrayList<>(options.size());
        Set<String> seen = new HashSet<>();
        for (OutboundWhatsAppPayload.InteractiveOption opt : options) {
            String candidate = opt.title();
            int counter = 2;
            while (!seen.add(candidate)) {
                String suffix = " " + counter;
                int baseLimit = Math.max(1, maxLen - suffix.length());
                String base = shortenSafely(opt.title().replace(ELLIPSIS, ""), baseLimit);
                candidate = base + suffix;
                if (candidate.length() > maxLen) {
                    candidate = safeUnicodePrefix(base, baseLimit) + suffix;
                }
                counter++;
            }
            result.add(new OutboundWhatsAppPayload.InteractiveOption(opt.id(), candidate, opt.description()));
        }
        return result;
    }

    /**
     * Shortens body text to at most {@code maxLen} characters while preserving intentional line
     * breaks ({@code \n}) for structured prompts such as booking confirmations.
     */
    static String shortenBodyPreservingNewlines(String raw, int maxLen) {
        if (maxLen <= 0 || raw == null) {
            return "";
        }
        String normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalized.length() <= maxLen) {
            return normalized;
        }
        if (maxLen == 1) {
            return ELLIPSIS;
        }
        int budget = maxLen - ELLIPSIS.length();
        String candidate;
        if (isWordBoundary(normalized.charAt(budget))) {
            candidate = normalized.substring(0, budget);
        } else {
            int lastSpace = normalized.lastIndexOf(' ', budget - 1);
            int lastNewline = normalized.lastIndexOf('\n', budget - 1);
            int cut = Math.max(lastSpace, lastNewline);
            if (cut > 0) {
                candidate = normalized.substring(0, cut);
            } else {
                candidate = safeUnicodePrefix(normalized, budget);
            }
        }
        candidate = cleanTrailingFragments(candidate);
        if (candidate.isEmpty()) {
            candidate = safeUnicodePrefix(normalized, budget);
        }
        return candidate + ELLIPSIS;
    }

    /**
     * Shortens {@code raw} to at most {@code maxLen} characters without awkward mid-word cuts,
     * dangling connectors, unclosed parentheses, or broken Unicode/Devanagari combining marks.
     */
    static String shortenSafely(String raw, int maxLen) {
        if (maxLen <= 0) {
            return "";
        }
        String cleaned = normalizeWhitespace(raw);
        if (cleaned.length() <= maxLen) {
            return cleaned;
        }
        if (maxLen == 1) {
            return ELLIPSIS;
        }
        int budget = maxLen - ELLIPSIS.length();
        String candidate;
        if (isWordBoundary(cleaned.charAt(budget))) {
            candidate = cleaned.substring(0, budget);
        } else {
            int lastSpace = cleaned.lastIndexOf(' ', budget - 1);
            if (lastSpace > 0) {
                candidate = cleaned.substring(0, lastSpace);
            } else {
                candidate = safeUnicodePrefix(cleaned, budget);
            }
        }
        candidate = cleanTrailingFragments(candidate);
        if (candidate.isEmpty()) {
            candidate = safeUnicodePrefix(cleaned, budget);
        }
        return candidate + ELLIPSIS;
    }

    private static String cleanTrailingFragments(String input) {
        String s = input.trim();
        // Drop trailing unclosed opening parenthesis fragment (e.g. "गीजर और उपकरण (बिजली")
        int openCount = 0;
        int lastUnmatchedOpen = -1;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '(') {
                if (openCount == 0) {
                    lastUnmatchedOpen = i;
                }
                openCount++;
            } else if (ch == ')' && openCount > 0) {
                openCount--;
                if (openCount == 0) {
                    lastUnmatchedOpen = -1;
                }
            }
        }
        if (openCount > 0 && lastUnmatchedOpen > 0) {
            String beforeParen = s.substring(0, lastUnmatchedOpen).trim();
            if (!beforeParen.isEmpty()) {
                s = beforeParen;
            }
        }

        s = stripTrailingPunctuation(s);
        // Drop a trailing dangling connector word (e.g., "Fan repair and" -> "Fan repair")
        int lastSpace = s.lastIndexOf(' ');
        if (lastSpace > 0) {
            String lastWord = s.substring(lastSpace + 1).toLowerCase(Locale.ROOT);
            if (DANGLING_CONNECTORS.contains(lastWord)) {
                String withoutConnector = stripTrailingPunctuation(s.substring(0, lastSpace));
                if (withoutConnector.length() >= 3) {
                    s = withoutConnector;
                }
            }
        }
        while (!s.isEmpty()
                && (s.charAt(s.length() - 1) == DEVANAGARI_VIRAMA
                        || Character.isHighSurrogate(s.charAt(s.length() - 1)))) {
            s = s.substring(0, s.length() - 1);
        }
        return s.trim();
    }

    private static String stripTrailingPunctuation(String s) {
        int end = s.length();
        while (end > 0) {
            char ch = s.charAt(end - 1);
            if (Character.isWhitespace(ch)
                    || ch == ','
                    || ch == ':'
                    || ch == ';'
                    || ch == '-'
                    || ch == '/'
                    || ch == '(') {
                end--;
            } else {
                break;
            }
        }
        return s.substring(0, end);
    }

    private static String safeUnicodePrefix(String text, int maxChars) {
        int end = Math.min(text.length(), maxChars);
        // Never leave a trailing high surrogate, Devanagari virama, or split combining mark
        while (end > 1 && end < text.length() && isCombiningMark(text.charAt(end))) {
            end--;
        }
        while (end > 1
                && (Character.isHighSurrogate(text.charAt(end - 1)) || text.charAt(end - 1) == DEVANAGARI_VIRAMA)) {
            end--;
        }
        return text.substring(0, end).trim();
    }

    private static boolean isCombiningMark(char ch) {
        int type = Character.getType(ch);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }

    private static boolean isWordBoundary(char ch) {
        return Character.isWhitespace(ch) || ch == ',' || ch == '/' || ch == '(' || ch == '-';
    }

    private static String normalizeWhitespace(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return WHITESPACE.matcher(raw.trim()).replaceAll(" ");
    }

    private static String nonBlankOrDefault(String value, String fallback) {
        return value != null && !value.isBlank() ? value : fallback;
    }
}
