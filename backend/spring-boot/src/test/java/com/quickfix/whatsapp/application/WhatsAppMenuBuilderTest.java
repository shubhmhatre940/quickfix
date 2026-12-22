package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.whatsapp.domain.OutboxMessageKind;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class WhatsAppMenuBuilderTest {

    private final WhatsAppMenuLimitsProperties limits =
            new WhatsAppMenuLimitsProperties(3, 10, 20, 24, 72, 24, 30, 4, 5, 10);
    private final WhatsAppMenuBuilder builder = new WhatsAppMenuBuilder(limits);

    @Test
    void usesReplyButtonsForUpToThreeChoicesAndShortensAtWordBoundariesWithUniqueTitles() {
        List<WhatsAppMenuBuilder.MenuChoice> choices = List.of(
                new WhatsAppMenuBuilder.MenuChoice("c1", "Electrician", null),
                new WhatsAppMenuBuilder.MenuChoice("c2", "Very Long Carpenter Service Alpha", null),
                new WhatsAppMenuBuilder.MenuChoice("c3", "Very Long Carpenter Service Beta", null));

        OutboundWhatsAppPayload menu =
                builder.buildMenu("Pick category", "Select", "Categories", choices, 0, "Previous", "Next", "en");

        assertThat(menu.kind()).isEqualTo(OutboxMessageKind.REPLY_BUTTONS);
        assertThat(menu.options()).hasSize(3);
        assertThat(menu.options().stream().map(OutboundWhatsAppPayload.InteractiveOption::id))
                .containsExactly("c1", "c2", "c3");
        assertThat(menu.options())
                .allSatisfy(btn -> assertThat(btn.title().length()).isLessThanOrEqualTo(limits.maxButtonTitleLength()));
        // Reply button titles must be unique per Meta Cloud API rules
        assertThat(menu.options().stream()
                        .map(OutboundWhatsAppPayload.InteractiveOption::title)
                        .distinct())
                .hasSize(3);
    }

    @Test
    void shortensLongListRowTitlesAtWordBoundaryAndMovesFullNameToDescriptionKeepingIdsUnchanged() {
        List<WhatsAppMenuBuilder.MenuChoice> electricianServices = List.of(
                new WhatsAppMenuBuilder.MenuChoice("svc_1", "Fan repair and installation", null),
                new WhatsAppMenuBuilder.MenuChoice("svc_2", "Switch and socket", null),
                new WhatsAppMenuBuilder.MenuChoice("svc_3", "Lights and fittings", null),
                new WhatsAppMenuBuilder.MenuChoice("svc_4", "Wiring, MCB and power problems", null),
                new WhatsAppMenuBuilder.MenuChoice("svc_5", "Geyser and appliance electrical work", null));

        OutboundWhatsAppPayload menu = builder.buildMenu(
                "[TEST MODE] Choose a sub-service for Electrician:",
                "Choose option",
                "Sub-services",
                electricianServices,
                0,
                "Previous",
                "Next",
                "en");

        assertThat(menu.kind()).isEqualTo(OutboxMessageKind.LIST);
        assertThat(menu.listButtonLabel().length()).isLessThanOrEqualTo(limits.maxListButtonTextLength());
        assertThat(menu.listSectionTitle().length()).isLessThanOrEqualTo(limits.maxListSectionTitleLength());
        assertThat(menu.options()).hasSize(5);

        // IDs are completely unchanged
        assertThat(menu.options().stream().map(OutboundWhatsAppPayload.InteractiveOption::id))
                .containsExactly("svc_1", "svc_2", "svc_3", "svc_4", "svc_5");

        // Long titles shortened cleanly without awkward mid-word slices, with full name in description
        OutboundWhatsAppPayload.InteractiveOption fan = menu.options().get(0);
        assertThat(fan.title()).isEqualTo("Fan repair…").doesNotContain("installa");
        assertThat(fan.title().length()).isLessThanOrEqualTo(24);
        assertThat(fan.description()).isEqualTo("Fan repair and installation");

        // Short titles remain untouched with null description
        OutboundWhatsAppPayload.InteractiveOption sw = menu.options().get(1);
        assertThat(sw.title()).isEqualTo("Switch and socket");
        assertThat(sw.description()).isNull();

        OutboundWhatsAppPayload.InteractiveOption wiring = menu.options().get(3);
        assertThat(wiring.title()).isEqualTo("Wiring, MCB and power…");
        assertThat(wiring.description()).isEqualTo("Wiring, MCB and power problems");

        OutboundWhatsAppPayload.InteractiveOption geyser = menu.options().get(4);
        assertThat(geyser.title()).isEqualTo("Geyser and appliance…");
        assertThat(geyser.description()).isEqualTo("Geyser and appliance electrical work");
    }

    @Test
    void shortensHindiAndMarathiLabelsSafelyWithoutUnclosedParensOrBrokenDevanagari() {
        List<WhatsAppMenuBuilder.MenuChoice> localizedChoices = List.of(
                new WhatsAppMenuBuilder.MenuChoice("hi_1", "गीजर और उपकरण (बिजली संबंधी)", null),
                new WhatsAppMenuBuilder.MenuChoice("mr_1", "गिझर आणि उपकरणे (विजेशी संबंधित)", null),
                new WhatsAppMenuBuilder.MenuChoice("mr_2", "कुलूप किंवा कडी दुरुस्त करायची किंवा बदलायची आहे", null),
                new WhatsAppMenuBuilder.MenuChoice("hi_2", "स्विच टूटा है या चिंगारी निकल रही है", null));

        OutboundWhatsAppPayload menu = builder.buildMenu(
                "समस्या चुनें", "विकल्प चुनें", "सामान्य समस्याएँ", localizedChoices, 0, "पिछला पेज", "अगला पेज", "hi");

        assertThat(menu.kind()).isEqualTo(OutboxMessageKind.LIST);
        for (int i = 0; i < localizedChoices.size(); i++) {
            OutboundWhatsAppPayload.InteractiveOption row = menu.options().get(i);
            assertThat(row.id()).isEqualTo(localizedChoices.get(i).id());
            assertThat(row.title().length()).isLessThanOrEqualTo(24);
            assertThat(row.title()).doesNotContain("(");
            assertThat(row.description()).isEqualTo(localizedChoices.get(i).title());
            assertThat(row.description().length()).isLessThanOrEqualTo(72);
        }
    }

    @Test
    void usesSinglePageListForFourToTenChoices() {
        List<WhatsAppMenuBuilder.MenuChoice> choices = IntStream.rangeClosed(1, 7)
                .mapToObj(i -> new WhatsAppMenuBuilder.MenuChoice("s" + i, "Service " + i, "Desc " + i))
                .toList();

        OutboundWhatsAppPayload menu =
                builder.buildMenu("Pick service", "Choose", "Services", choices, 0, "Previous", "Next", "en");

        assertThat(menu.kind()).isEqualTo(OutboxMessageKind.LIST);
        assertThat(menu.options()).hasSize(7);
        assertThat(menu.options())
                .noneMatch(o -> WhatsAppMenuBuilder.NEXT_PAGE_ID.equals(o.id())
                        || WhatsAppMenuBuilder.PREV_PAGE_ID.equals(o.id()));
    }

    @Test
    void paginatesLargeCatalogueAutomaticallyWithinProviderLimit() {
        // 25 choices with max 10 rows -> 8 items per page + up to 2 nav rows = 4 pages (8, 8, 8, 1)
        List<WhatsAppMenuBuilder.MenuChoice> choices = IntStream.rangeClosed(1, 25)
                .mapToObj(i -> new WhatsAppMenuBuilder.MenuChoice("item_" + i, "Catalogue Item " + i, null))
                .toList();

        OutboundWhatsAppPayload page0 =
                builder.buildMenu("Pick service", "Choose", "Services", choices, 0, "Previous", "Next", "en");
        assertThat(page0.kind()).isEqualTo(OutboxMessageKind.LIST);
        assertThat(page0.bodyText()).contains("(1/4)");
        assertThat(page0.options()).hasSize(9); // 8 items + Next
        assertThat(page0.options().get(8).id()).isEqualTo(WhatsAppMenuBuilder.NEXT_PAGE_ID);

        OutboundWhatsAppPayload page1 =
                builder.buildMenu("Pick service", "Choose", "Services", choices, 1, "Previous", "Next", "en");
        assertThat(page1.bodyText()).contains("(2/4)");
        assertThat(page1.options()).hasSize(10); // 8 items + Previous + Next
        assertThat(page1.options().get(8).id()).isEqualTo(WhatsAppMenuBuilder.PREV_PAGE_ID);
        assertThat(page1.options().get(9).id()).isEqualTo(WhatsAppMenuBuilder.NEXT_PAGE_ID);

        OutboundWhatsAppPayload lastPage =
                builder.buildMenu("Pick service", "Choose", "Services", choices, 3, "Previous", "Next", "en");
        assertThat(lastPage.bodyText()).contains("(4/4)");
        assertThat(lastPage.options()).hasSize(2); // 1 remaining item + Previous
        assertThat(lastPage.options().get(0).id()).isEqualTo("item_25");
        assertThat(lastPage.options().get(1).id()).isEqualTo(WhatsAppMenuBuilder.PREV_PAGE_ID);
    }

    @Test
    void rejectsPayloadsThatViolateMetaInteractiveLimits() {
        OutboundWhatsAppPayload overlongRowTitle = OutboundWhatsAppPayload.list(
                "Choose",
                "Select",
                "Services",
                List.of(new OutboundWhatsAppPayload.InteractiveOption(
                        "s1", "This row title clearly exceeds 24 characters", null)),
                "en");
        assertThatThrownBy(() -> builder.validateMetaCompliance(overlongRowTitle))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("row title");

        OutboundWhatsAppPayload overlongButtonTitle = OutboundWhatsAppPayload.replyButtons(
                "Choose",
                List.of(new OutboundWhatsAppPayload.InteractiveOption("b1", "Way longer than twenty chars", null)),
                "en");
        assertThatThrownBy(() -> builder.validateMetaCompliance(overlongButtonTitle))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("button title");

        OutboundWhatsAppPayload overlongListButton = OutboundWhatsAppPayload.list(
                "Choose",
                "This button text exceeds twenty chars",
                "Services",
                List.of(new OutboundWhatsAppPayload.InteractiveOption("s1", "Fan", null)),
                "en");
        assertThatThrownBy(() -> builder.validateMetaCompliance(overlongListButton))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("list button text");
    }

    @Test
    void validatesEveryLocalizedBotInteractiveMenuAndPreservesMultilineBodyAcrossAllLanguages() {
        WhatsAppTemplateProperties tplProps = new WhatsAppTemplateProperties(
                "en",
                "booking_confirmed",
                "booking_scheduled_reminder",
                "technician_offer_alert",
                "technician_assigned_tracking",
                "arrival_otp_verification",
                "quote_approval_request",
                "job_completion_confirmation",
                "payment_confirmation_request",
                "booking_followup_reminder",
                "weekly_commission_statement",
                "weekly_commission_reminder");
        WhatsAppMessageLocalizer localizer =
                new WhatsAppMessageLocalizer(new ConfigurableWhatsAppTemplateResolver(tplProps));

        for (String lang : List.of("en", "hi", "mr")) {
            String selectBtn = localizer.get(lang, "list.select.button");
            assertThat(selectBtn.length()).isLessThanOrEqualTo(20);
            for (String sectionKey : List.of("list.categories.title", "list.services.title", "list.issues.title")) {
                assertThat(localizer.get(lang, sectionKey).length()).isLessThanOrEqualTo(24);
            }
            for (String btnKey : List.of(
                    "btn.lang.en",
                    "btn.lang.hi",
                    "btn.lang.mr",
                    "btn.cancel",
                    "btn.cancel.booking",
                    "btn.confirm.booking",
                    "btn.skip.continue",
                    "btn.continue",
                    "btn.use.selected",
                    "btn.other.issue",
                    "btn.schedule.opening",
                    "btn.new.booking",
                    "btn.prev.page",
                    "btn.next.page")) {
                assertThat(localizer.get(lang, btnKey).length()).isLessThanOrEqualTo(20);
            }

            // 1. Language prompt
            builder.validateMetaCompliance(builder.buildMenu(
                    "[TEST MODE] " + localizer.get(lang, "welcome.language"),
                    selectBtn,
                    localizer.get(lang, "list.categories.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice("lang_en", localizer.get(lang, "btn.lang.en"), null),
                            new WhatsAppMenuBuilder.MenuChoice("lang_hi", localizer.get(lang, "btn.lang.hi"), null),
                            new WhatsAppMenuBuilder.MenuChoice("lang_mr", localizer.get(lang, "btn.lang.mr"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang));

            // 2. Description optional prompt
            builder.validateMetaCompliance(builder.buildMenu(
                    "[TEST MODE] " + localizer.get(lang, "prompt.description.optional", "Switch broken or sparking"),
                    selectBtn,
                    localizer.get(lang, "list.issues.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice("btn_use", localizer.get(lang, "btn.continue"), null),
                            new WhatsAppMenuBuilder.MenuChoice("btn_cancel", localizer.get(lang, "btn.cancel"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang));

            // 3. Media prompt
            builder.validateMetaCompliance(builder.buildMenu(
                    "[TEST MODE] " + localizer.get(lang, "prompt.media", 4),
                    selectBtn,
                    localizer.get(lang, "list.categories.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice(
                                    "btn_continue", localizer.get(lang, "btn.skip.continue"), null),
                            new WhatsAppMenuBuilder.MenuChoice("btn_cancel", localizer.get(lang, "btn.cancel"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang));

            // 4. Off-hours scheduling prompt
            builder.validateMetaCompliance(builder.buildMenu(
                    "[TEST MODE] "
                            + localizer.get(
                                    lang, "prompt.offhours", "09:00-21:00 Asia/Kolkata", "23 Dec 2026, 09:00 AM"),
                    selectBtn,
                    localizer.get(lang, "list.categories.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice(
                                    "btn_schedule", localizer.get(lang, "btn.schedule.opening"), null),
                            new WhatsAppMenuBuilder.MenuChoice("btn_cancel", localizer.get(lang, "btn.cancel"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang));

            // 5. Confirmation prompt (normal + extreme 1000-char description to verify 1024-char cap & \n preservation)
            String normalConfirm = "[TEST MODE] "
                    + localizer.get(
                            lang,
                            "prompt.confirmation",
                            "Geyser and appliance electrical work",
                            "Ceiling fan making loud noise",
                            "Azad Nagar (400053)",
                            "249",
                            localizer.get(lang, "visitfee.placeholder.tag"),
                            "Free cancellation before technician assignment.",
                            "");
            OutboundWhatsAppPayload confirmPayload = builder.buildMenu(
                    normalConfirm,
                    selectBtn,
                    localizer.get(lang, "list.categories.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice(
                                    "btn_confirm", localizer.get(lang, "btn.confirm.booking"), null),
                            new WhatsAppMenuBuilder.MenuChoice("btn_cancel", localizer.get(lang, "btn.cancel"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang);
            builder.validateMetaCompliance(confirmPayload);
            assertThat(confirmPayload.bodyText()).contains("\n");

            String longConfirm = normalConfirm + "\n" + "Detailed description text ".repeat(50);
            OutboundWhatsAppPayload cappedConfirm = builder.buildMenu(
                    longConfirm,
                    selectBtn,
                    localizer.get(lang, "list.categories.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice(
                                    "btn_confirm", localizer.get(lang, "btn.confirm.booking"), null),
                            new WhatsAppMenuBuilder.MenuChoice("btn_cancel", localizer.get(lang, "btn.cancel"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang);
            builder.validateMetaCompliance(cappedConfirm);
            assertThat(cappedConfirm.bodyText().length()).isLessThanOrEqualTo(1024);
            assertThat(cappedConfirm.bodyText()).contains("\n");

            // 6. Booking created & 7. Active booking reminder
            OutboundWhatsAppPayload createdPayload = builder.buildMenu(
                    "[TEST MODE] "
                            + localizer.get(
                                    lang,
                                    "booking.created",
                                    "QF-2026-1001",
                                    "Fan repair",
                                    "Azad Nagar",
                                    "199",
                                    localizer.get(lang, "visitfee.placeholder.tag")),
                    selectBtn,
                    localizer.get(lang, "list.categories.title"),
                    List.of(new WhatsAppMenuBuilder.MenuChoice(
                            "btn_cancel", localizer.get(lang, "btn.cancel.booking"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang);
            builder.validateMetaCompliance(createdPayload);
            assertThat(createdPayload.bodyText()).contains("\n");

            builder.validateMetaCompliance(builder.buildMenu(
                    "[TEST MODE] " + localizer.get(lang, "booking.active.reminder", "QF-2026-1001"),
                    selectBtn,
                    localizer.get(lang, "list.categories.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice(
                                    "btn_cancel", localizer.get(lang, "btn.cancel.booking"), null),
                            new WhatsAppMenuBuilder.MenuChoice(
                                    "btn_restart", localizer.get(lang, "btn.new.booking"), null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang));
        }
    }

    @Test
    void handlesSmallIssueMenusAsReplyButtonsWithin20CharsKeepingIdsIntact() {
        List<WhatsAppMenuBuilder.MenuChoice> smallIssueMenu = List.of(
                new WhatsAppMenuBuilder.MenuChoice("iss_1", "Repair or replace lock or latch", null),
                new WhatsAppMenuBuilder.MenuChoice("iss_2", "Small custom work (quote on visit)", null),
                new WhatsAppMenuBuilder.MenuChoice("iss_other", "Other issue", null));

        OutboundWhatsAppPayload menu = builder.buildMenu(
                "Choose issue:", "Choose option", "Common issues", smallIssueMenu, 0, "Previous", "Next", "en");

        assertThat(menu.kind()).isEqualTo(OutboxMessageKind.REPLY_BUTTONS);
        assertThat(menu.options()).hasSize(3);
        assertThat(menu.options().stream().map(OutboundWhatsAppPayload.InteractiveOption::id))
                .containsExactly("iss_1", "iss_2", "iss_other");
        assertThat(menu.options()).allSatisfy(btn -> {
            assertThat(btn.title().length()).isLessThanOrEqualTo(20);
            assertThat(btn.title()).doesNotContain("(");
            assertThat(btn.description()).isNull();
        });
    }
}
