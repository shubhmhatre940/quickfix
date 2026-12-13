package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.quickfix.whatsapp.domain.OutboxMessageKind;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class WhatsAppMenuBuilderTest {

    private final WhatsAppMenuLimitsProperties limits =
            new WhatsAppMenuLimitsProperties(3, 10, 20, 24, 72, 24, 30, 4, 5, 10);
    private final WhatsAppMenuBuilder builder = new WhatsAppMenuBuilder(limits);

    @Test
    void usesReplyButtonsForUpToThreeChoicesAndTruncatesTitles() {
        List<WhatsAppMenuBuilder.MenuChoice> choices = List.of(
                new WhatsAppMenuBuilder.MenuChoice("c1", "Electrician", null),
                new WhatsAppMenuBuilder.MenuChoice("c2", "Plumber", null),
                new WhatsAppMenuBuilder.MenuChoice("c3", "Very Long Carpenter Service Title", null));

        OutboundWhatsAppPayload menu =
                builder.buildMenu("Pick category", "Select", "Categories", choices, 0, "Previous", "Next", "en");

        assertThat(menu.kind()).isEqualTo(OutboxMessageKind.REPLY_BUTTONS);
        assertThat(menu.options()).hasSize(3);
        assertThat(menu.options().get(2).title().length()).isLessThanOrEqualTo(limits.maxButtonTitleLength());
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
}
