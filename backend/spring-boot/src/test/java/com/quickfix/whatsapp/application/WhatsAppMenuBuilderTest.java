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
}
