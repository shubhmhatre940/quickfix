package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.quickfix.booking.api.BookingCaptureService;
import com.quickfix.booking.api.BookingMediaDraftDto;
import com.quickfix.booking.api.BookingPreviewDto;
import com.quickfix.booking.api.BookingRequestDto;
import com.quickfix.booking.api.BookingStatus;
import com.quickfix.catalogue.api.BotCataloguePageDto;
import com.quickfix.catalogue.api.BotCatalogueService;
import com.quickfix.catalogue.api.BotCategoryDto;
import com.quickfix.catalogue.api.BotIssueDto;
import com.quickfix.catalogue.api.BotServiceDto;
import com.quickfix.catalogue.api.TranslationReviewStatus;
import com.quickfix.dispatch.api.DispatchOfferActionService;
import com.quickfix.identity.api.ResolvedWhatsAppSenderDto;
import com.quickfix.identity.api.WhatsAppSenderLookupService;
import com.quickfix.identity.api.WhatsAppSenderRole;
import com.quickfix.shared.application.RuntimeStatusService;
import com.quickfix.shared.web.RuntimeStatusDto;
import com.quickfix.whatsapp.domain.ConversationEntity;
import com.quickfix.whatsapp.domain.ConversationState;
import com.quickfix.whatsapp.domain.WebhookEventType;
import com.quickfix.whatsapp.repository.ConversationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WhatsAppConversationEngineTest {

    private static final String CUSTOMER_PHONE = "+919811112222";
    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID CAT_ID = UUID.randomUUID();
    private static final UUID SVC_ID = UUID.randomUUID();
    private static final UUID ISSUE_ID = UUID.randomUUID();
    private static final UUID AREA_ID = UUID.randomUUID();

    private ConversationRepository conversationRepository;
    private WhatsAppSenderLookupService senderLookupService;
    private BotCatalogueService botCatalogueService;
    private BookingCaptureService bookingCaptureService;
    private DispatchOfferActionService dispatchOfferActionService;
    private FakeWhatsAppProvider fakeProvider;
    private WhatsAppOutboxService outboxService;
    private AtomicReference<Instant> currentClock;
    private Map<String, ConversationEntity> conversationsByPhone;
    private List<OutboundWhatsAppPayload> enqueuedPayloads;
    private WhatsAppConversationEngine engine;

    @BeforeEach
    void setUp() {
        conversationsByPhone = new HashMap<>();
        enqueuedPayloads = new ArrayList<>();
        currentClock = new AtomicReference<>(Instant.parse("2026-12-13T05:00:00Z")); // 10:30 IST

        conversationRepository = mock(ConversationRepository.class);
        when(conversationRepository.findByPhoneE164(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(conversationsByPhone.get(inv.getArgument(0))));
        when(conversationRepository.findByPhoneE164ForUpdate(anyString()))
                .thenAnswer(inv -> Optional.ofNullable(conversationsByPhone.get(inv.getArgument(0))));
        when(conversationRepository.save(any())).thenAnswer(inv -> {
            ConversationEntity entity = inv.getArgument(0);
            conversationsByPhone.put(entity.getPhoneE164(), entity);
            return entity;
        });
        when(conversationRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ConversationEntity entity = inv.getArgument(0);
            conversationsByPhone.put(entity.getPhoneE164(), entity);
            return entity;
        });

        senderLookupService = mock(WhatsAppSenderLookupService.class);
        when(senderLookupService.resolveOrRegisterSender(eq(CUSTOMER_PHONE), any()))
                .thenReturn(new ResolvedWhatsAppSenderDto(
                        WhatsAppSenderRole.CUSTOMER, null, CUSTOMER_ID, CUSTOMER_PHONE, "Asha", "en"));

        botCatalogueService = mock(BotCatalogueService.class);
        BotIssueDto issue = new BotIssueDto(
                ISSUE_ID, "fan-not-working", 1, "Fan not working", "en", TranslationReviewStatus.REVIEWED);
        BotServiceDto service = new BotServiceDto(
                SVC_ID,
                CAT_ID,
                "elec-fan",
                1,
                "Fan repair",
                "en",
                TranslationReviewStatus.REVIEWED,
                "INSPECT",
                "ELEC",
                List.of(issue));
        BotCategoryDto category = new BotCategoryDto(
                CAT_ID,
                "electrician",
                1,
                "bolt",
                "Electrician",
                "en",
                TranslationReviewStatus.REVIEWED,
                List.of(service));
        BotCataloguePageDto page = new BotCataloguePageDto("en", 0, 50, 1, 1, 1, Instant.now(), List.of(category));
        when(botCatalogueService.getActiveCatalogue(anyString(), any(), anyInt(), anyInt()))
                .thenReturn(page);

        bookingCaptureService = mock(BookingCaptureService.class);
        when(bookingCaptureService.resolveMatchingServiceArea(any(), any(), any()))
                .thenReturn(Optional.of(AREA_ID));
        when(bookingCaptureService.storeCustomerMedia(anyString(), anyString(), anyString(), any()))
                .thenReturn(new BookingMediaDraftDto("IMAGE", "m1", "booking-media/1.png", "image/png", 12, "abc"));

        fakeProvider = new FakeWhatsAppProvider();
        dispatchOfferActionService = mock(DispatchOfferActionService.class);
        when(dispatchOfferActionService.retryCustomerNoTechnicianBooking(any())).thenReturn(Optional.empty());
        when(dispatchOfferActionService.findLatestPendingOfferIdForTechnician(any()))
                .thenReturn(Optional.empty());
        outboxService = mock(WhatsAppOutboxService.class);
        when(outboxService.enqueueSessionMessage(any(), anyString(), any())).thenAnswer(inv -> {
            enqueuedPayloads.add(inv.getArgument(2));
            return null;
        });
        when(outboxService.enqueueSessionMessage(any(), anyString(), any(), any(), anyInt()))
                .thenAnswer(inv -> {
                    enqueuedPayloads.add(inv.getArgument(2));
                    return null;
                });

        RuntimeStatusService runtimeStatusService = mock(RuntimeStatusService.class);
        when(runtimeStatusService.getRuntimeStatus())
                .thenReturn(new RuntimeStatusDto(true, "Asia/Kolkata", List.of("en", "hi", "mr"), "TEST MODE"));

        WhatsAppMenuLimitsProperties limits = new WhatsAppMenuLimitsProperties(3, 10, 20, 24, 72, 24, 30, 4, 5, 10);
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
        WhatsAppMenuBuilder menuBuilder = new WhatsAppMenuBuilder(limits);

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        Clock mutableClock = new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return currentClock.get();
            }
        };

        engine = new WhatsAppConversationEngine(
                conversationRepository,
                senderLookupService,
                botCatalogueService,
                bookingCaptureService,
                dispatchOfferActionService,
                fakeProvider,
                outboxService,
                menuBuilder,
                localizer,
                limits,
                runtimeStatusService,
                mapper,
                mutableClock);
    }

    @Test
    void walksEveryTransitionIncludingInvalidInputOffHoursSchedulingCreationAndCancellation() {
        Instant nextOpening = Instant.parse("2026-12-14T03:30:00Z"); // 09:00 IST next day
        when(bookingCaptureService.previewBooking(eq(SVC_ID), eq(AREA_ID), any()))
                .thenReturn(new BookingPreviewDto(
                        SVC_ID,
                        CAT_ID,
                        AREA_ID,
                        "Fan repair",
                        "Azad Nagar (400053)",
                        19900,
                        true,
                        false,
                        true,
                        false,
                        "Free cancellation before technician assignment.",
                        true,
                        nextOpening,
                        "09:00-21:00 Asia/Kolkata"));

        UUID bookingId = UUID.randomUUID();
        when(bookingCaptureService.createServiceRequest(any()))
                .thenReturn(new BookingRequestDto(
                        bookingId,
                        "QF-2026-999111",
                        CUSTOMER_ID,
                        SVC_ID,
                        "Fan repair",
                        "Azad Nagar (400053)",
                        BookingStatus.CREATED,
                        19900,
                        true,
                        false,
                        "Free cancellation",
                        nextOpening,
                        true,
                        1,
                        currentClock.get(),
                        null));
        when(bookingCaptureService.cancelBeforeAssignment(eq(bookingId), eq(CUSTOMER_ID), anyString()))
                .thenReturn(new BookingRequestDto(
                        bookingId,
                        "QF-2026-999111",
                        CUSTOMER_ID,
                        SVC_ID,
                        "Fan repair",
                        "Azad Nagar (400053)",
                        BookingStatus.CANCELLED,
                        19900,
                        true,
                        false,
                        "Free cancellation",
                        nextOpening,
                        true,
                        1,
                        currentClock.get(),
                        currentClock.get()));

        // 1. Hi -> AWAITING_LANGUAGE
        sendText("e1", "Hi");
        assertState(ConversationState.AWAITING_LANGUAGE);

        // 2. Invalid language input stays in AWAITING_LANGUAGE
        sendText("e2", "klingon");
        assertState(ConversationState.AWAITING_LANGUAGE);
        assertThat(lastPayload().bodyText()).contains("choose your language");

        // 3. Choose English -> AWAITING_CATEGORY
        sendInteractive("e3", "lang_en");
        assertState(ConversationState.AWAITING_CATEGORY);

        // 4. Invalid category stays in AWAITING_CATEGORY
        sendText("e4", "nonexistent");
        assertState(ConversationState.AWAITING_CATEGORY);

        // 5. Pick Electrician -> AWAITING_SUB_SERVICE
        sendInteractive("e5", "cat_" + CAT_ID);
        assertState(ConversationState.AWAITING_SUB_SERVICE);

        // 6. Pick Fan repair -> AWAITING_ISSUE_SELECTION
        sendInteractive("e6", "svc_" + SVC_ID);
        assertState(ConversationState.AWAITING_ISSUE_SELECTION);

        // 7. Pick issue -> AWAITING_ISSUE_DESCRIPTION
        sendInteractive("e7", "iss_" + ISSUE_ID);
        assertState(ConversationState.AWAITING_ISSUE_DESCRIPTION);

        // 8. Too-short description stays in AWAITING_ISSUE_DESCRIPTION
        sendText("e8", "no");
        assertState(ConversationState.AWAITING_ISSUE_DESCRIPTION);

        // 9. Valid description -> AWAITING_MEDIA
        sendText("e9", "Bedroom ceiling fan stopped spinning");
        assertState(ConversationState.AWAITING_MEDIA);

        // 10. Optional photo saved privately, then Continue -> AWAITING_LOCATION
        sendImage("e10", "media-photo-1");
        assertState(ConversationState.AWAITING_MEDIA);
        sendInteractive("e11", "btn_continue");
        assertState(ConversationState.AWAITING_LOCATION);

        // 11. Manual address outside operating hours -> AWAITING_OPERATING_HOURS_CHOICE
        sendText("e12", "Flat 12, Azad Nagar, Andheri West 400053");
        assertState(ConversationState.AWAITING_OPERATING_HOURS_CHOICE);
        assertThat(lastPayload().bodyText()).contains("09:00-21:00 Asia/Kolkata");

        // 12. Accept scheduling for next opening -> AWAITING_CONFIRMATION
        sendInteractive("e13", "btn_schedule_opening");
        assertState(ConversationState.AWAITING_CONFIRMATION);
        assertThat(lastPayload().bodyText()).contains("Rs 199").contains("PLACEHOLDER / TEST MODE");

        // 13. Confirm -> booking CREATED and conversation returns to IDLE so next message starts fresh
        sendInteractive("e14", "btn_confirm_booking");
        assertState(ConversationState.IDLE);
        assertThat(lastPayload().bodyText()).contains("QF-2026-999111");

        // 14. Cancel before assignment -> cancels active booking and returns conversation to IDLE
        sendInteractive("e15", "btn_cancel");
        assertState(ConversationState.IDLE);
        verify(bookingCaptureService).cancelBeforeAssignment(eq(bookingId), eq(CUSTOMER_ID), anyString());
    }

    @Test
    void handlesSessionTimeoutMidBookingCancelAtAnyStepOutOfOrderAndRoleGuards() {
        // Start flow then expire conversation after 35 minutes
        sendText("t1", "Hi");
        sendInteractive("t2", "lang_en");
        assertState(ConversationState.AWAITING_CATEGORY);

        currentClock.set(currentClock.get().plusSeconds(35 * 60L));
        sendText("t3", "Electrician");
        assertState(ConversationState.AWAITING_LANGUAGE);
        assertThat(lastPayload().bodyText()).contains("timed out");

        // Cancel draft cleanly from AWAITING_LANGUAGE
        sendText("t4", "CANCEL");
        assertState(ConversationState.IDLE);
        assertThat(lastPayload().bodyText()).contains("cancelled");

        // Out-of-order older event is ignored
        MetaWebhookParser.ParsedWebhookEvent staleEvent = new MetaWebhookParser.ParsedWebhookEvent(
                "t5-old",
                WebhookEventType.MESSAGE,
                CUSTOMER_PHONE,
                "Asha",
                currentClock.get().minusSeconds(120),
                new MetaWebhookParser.InboundMessagePayload("TEXT", "Hi", null, null, null, null, null, null, null),
                null);
        assertThat(engine.handleInboundMessage(staleEvent))
                .isEqualTo(WhatsAppConversationEngine.HandlingOutcome.IGNORED_OUT_OF_ORDER);

        // Registered Technician phone is directed to Technician Portal and never enters customer booking
        String techPhone = "+919822223333";
        when(senderLookupService.resolveOrRegisterSender(eq(techPhone), any()))
                .thenReturn(new ResolvedWhatsAppSenderDto(
                        WhatsAppSenderRole.TECHNICIAN, UUID.randomUUID(), null, techPhone, "Ramesh", "en"));
        MetaWebhookParser.ParsedWebhookEvent techMsg = new MetaWebhookParser.ParsedWebhookEvent(
                "tech-1",
                WebhookEventType.MESSAGE,
                techPhone,
                "Ramesh",
                currentClock.get().plusSeconds(5),
                new MetaWebhookParser.InboundMessagePayload(
                        "TEXT", "I am customer please book", null, null, null, null, null, null, null),
                null);
        engine.handleInboundMessage(techMsg);
        assertThat(lastPayload().bodyText()).contains("Technician Portal");
        verify(bookingCaptureService, never()).createServiceRequest(any());
    }

    @Test
    void producesExactlyOneReplyPerActionAndIgnoresStaleDuplicateButtonTaps() {
        enqueuedPayloads.clear();
        sendText("dup-1", "Hi");
        assertThat(enqueuedPayloads).hasSize(1);
        assertState(ConversationState.AWAITING_LANGUAGE);

        // Tap English -> exactly 1 category menu reply
        sendInteractive("dup-2", "lang_en");
        assertThat(enqueuedPayloads).hasSize(2);
        assertState(ConversationState.AWAITING_CATEGORY);

        // Stale duplicate tap of English right after entering AWAITING_CATEGORY -> 0 extra replies
        sendInteractive("dup-3", "lang_en");
        assertThat(enqueuedPayloads).hasSize(2);
        assertState(ConversationState.AWAITING_CATEGORY);

        // Tap Electrician -> exactly 1 sub-service reply
        sendInteractive("dup-4", "cat_" + CAT_ID);
        assertThat(enqueuedPayloads).hasSize(3);
        assertState(ConversationState.AWAITING_SUB_SERVICE);

        // Stale duplicate tap of Electrician right after entering AWAITING_SUB_SERVICE -> 0 extra replies
        sendInteractive("dup-5", "cat_" + CAT_ID);
        assertThat(enqueuedPayloads).hasSize(3);
        assertState(ConversationState.AWAITING_SUB_SERVICE);
    }

    @Test
    void restartsCleanlyFromEveryConversationStateUsingAllKeywords() {
        List<String> keywords = List.of("  hi  ", "Hello!", "RESTART", " menu ", "Start.");
        int idx = 0;
        for (ConversationState state : ConversationState.values()) {
            Instant now = currentClock.get().plusSeconds(10);
            currentClock.set(now);
            ConversationEntity existing = new ConversationEntity(
                    UUID.randomUUID(),
                    CUSTOMER_PHONE,
                    "CUSTOMER",
                    CUSTOMER_ID,
                    state,
                    "en",
                    now.minusSeconds(60),
                    now.plusSeconds(1800));
            conversationsByPhone.put(CUSTOMER_PHONE, existing);
            enqueuedPayloads.clear();

            String keyword = keywords.get(idx % keywords.size());
            sendText("restart-" + state.name() + "-" + idx, keyword);

            assertState(ConversationState.AWAITING_LANGUAGE);
            assertThat(enqueuedPayloads).hasSize(1);
            assertThat(lastPayload().bodyText()).contains("Welcome to QuickFix");
            idx++;
        }
    }

    @Test
    void handlesHiAfterBookingCreatedCancelledThirtyMinuteTimeoutAndSecondPhone() {
        // 1. "hi" after BOOKING_CREATED resets cleanly to welcome menu
        Instant base = currentClock.get();
        conversationsByPhone.put(
                CUSTOMER_PHONE,
                new ConversationEntity(
                        UUID.randomUUID(),
                        CUSTOMER_PHONE,
                        "CUSTOMER",
                        CUSTOMER_ID,
                        ConversationState.BOOKING_CREATED,
                        "en",
                        base.minusSeconds(30),
                        base.plusSeconds(1800)));
        enqueuedPayloads.clear();
        sendText("after-created", "hi");
        assertState(ConversationState.AWAITING_LANGUAGE);
        assertThat(lastPayload().bodyText()).contains("Welcome to QuickFix");

        // 2. "hi" after CANCELLED resets cleanly to welcome menu
        conversationsByPhone.put(
                CUSTOMER_PHONE,
                new ConversationEntity(
                        UUID.randomUUID(),
                        CUSTOMER_PHONE,
                        "CUSTOMER",
                        CUSTOMER_ID,
                        ConversationState.CANCELLED,
                        "en",
                        currentClock.get().minusSeconds(30),
                        currentClock.get().plusSeconds(1800)));
        enqueuedPayloads.clear();
        sendText("after-cancelled", "hi");
        assertState(ConversationState.AWAITING_LANGUAGE);
        assertThat(lastPayload().bodyText()).contains("Welcome to QuickFix");

        // 3. "hi" after 30-minute timeout resets cleanly to welcome menu
        sendInteractive("pick-en", "lang_en");
        assertState(ConversationState.AWAITING_CATEGORY);
        currentClock.set(currentClock.get().plusSeconds(35 * 60L));
        enqueuedPayloads.clear();
        sendText("after-timeout-hi", "hi");
        assertState(ConversationState.AWAITING_LANGUAGE);
        assertThat(lastPayload().bodyText()).contains("Welcome to QuickFix");

        // 4. Second phone number starts an independent conversation without affecting first phone
        String secondPhone = "+919855556666";
        UUID secondCustomerId = UUID.randomUUID();
        when(senderLookupService.resolveOrRegisterSender(eq(secondPhone), any()))
                .thenReturn(new ResolvedWhatsAppSenderDto(
                        WhatsAppSenderRole.CUSTOMER, null, secondCustomerId, secondPhone, "Meera", "en"));
        enqueuedPayloads.clear();
        currentClock.set(currentClock.get().plusSeconds(1));
        engine.handleInboundMessage(new MetaWebhookParser.ParsedWebhookEvent(
                "second-phone-hi",
                WebhookEventType.MESSAGE,
                secondPhone,
                "Meera",
                currentClock.get(),
                new MetaWebhookParser.InboundMessagePayload("TEXT", "hi", null, null, null, null, null, null, null),
                null));
        assertThat(conversationsByPhone.get(secondPhone).getState()).isEqualTo(ConversationState.AWAITING_LANGUAGE);
        assertThat(conversationsByPhone.get(CUSTOMER_PHONE).getState()).isEqualTo(ConversationState.AWAITING_LANGUAGE);
        assertThat(lastPayload().bodyText()).contains("Welcome to QuickFix");
    }

    @Test
    void toleratesSmallClockSkewButDropsGenuinelyOutOfOrderEvents() {
        sendText("skew-1", "hi");
        Instant lastTs = conversationsByPhone.get(CUSTOMER_PHONE).getLastInboundEventTs();

        // 5 seconds earlier than lastInboundEventTs -> within 15s tolerance, MUST be processed!
        MetaWebhookParser.ParsedWebhookEvent minorSkew = new MetaWebhookParser.ParsedWebhookEvent(
                "skew-2",
                WebhookEventType.MESSAGE,
                CUSTOMER_PHONE,
                "Asha",
                lastTs.minusSeconds(5),
                new MetaWebhookParser.InboundMessagePayload(
                        "INTERACTIVE", "English", "lang_en", null, null, null, null, null, null),
                null);
        assertThat(engine.handleInboundMessage(minorSkew))
                .isEqualTo(WhatsAppConversationEngine.HandlingOutcome.PROCESSED);
        assertState(ConversationState.AWAITING_CATEGORY);

        // Missing provider timestamp (null) -> MUST be processed, never dropped
        MetaWebhookParser.ParsedWebhookEvent nullTs = new MetaWebhookParser.ParsedWebhookEvent(
                "skew-3",
                WebhookEventType.MESSAGE,
                CUSTOMER_PHONE,
                "Asha",
                null,
                new MetaWebhookParser.InboundMessagePayload(
                        "TEXT", "restart", null, null, null, null, null, null, null),
                null);
        assertThat(engine.handleInboundMessage(nullTs)).isEqualTo(WhatsAppConversationEngine.HandlingOutcome.PROCESSED);
        assertState(ConversationState.AWAITING_LANGUAGE);

        // 60 seconds older -> genuinely out-of-order, dropped with IGNORED_OUT_OF_ORDER
        MetaWebhookParser.ParsedWebhookEvent stale = new MetaWebhookParser.ParsedWebhookEvent(
                "skew-4-old",
                WebhookEventType.MESSAGE,
                CUSTOMER_PHONE,
                "Asha",
                lastTs.minusSeconds(60),
                new MetaWebhookParser.InboundMessagePayload("TEXT", "hi", null, null, null, null, null, null, null),
                null);
        assertThat(engine.handleInboundMessage(stale))
                .isEqualTo(WhatsAppConversationEngine.HandlingOutcome.IGNORED_OUT_OF_ORDER);
    }

    private void sendText(String eventId, String text) {
        currentClock.set(currentClock.get().plusSeconds(1));
        engine.handleInboundMessage(new MetaWebhookParser.ParsedWebhookEvent(
                eventId,
                WebhookEventType.MESSAGE,
                CUSTOMER_PHONE,
                "Asha",
                currentClock.get(),
                new MetaWebhookParser.InboundMessagePayload("TEXT", text, null, null, null, null, null, null, null),
                null));
    }

    private void sendInteractive(String eventId, String interactiveId) {
        currentClock.set(currentClock.get().plusSeconds(1));
        engine.handleInboundMessage(new MetaWebhookParser.ParsedWebhookEvent(
                eventId,
                WebhookEventType.MESSAGE,
                CUSTOMER_PHONE,
                "Asha",
                currentClock.get(),
                new MetaWebhookParser.InboundMessagePayload(
                        "INTERACTIVE", interactiveId, interactiveId, null, null, null, null, null, null),
                null));
    }

    private void sendImage(String eventId, String mediaId) {
        currentClock.set(currentClock.get().plusSeconds(1));
        engine.handleInboundMessage(new MetaWebhookParser.ParsedWebhookEvent(
                eventId,
                WebhookEventType.MESSAGE,
                CUSTOMER_PHONE,
                "Asha",
                currentClock.get(),
                new MetaWebhookParser.InboundMessagePayload(
                        "IMAGE", "", null, mediaId, "image/png", null, null, null, null),
                null));
    }

    private void assertState(ConversationState expected) {
        assertThat(conversationsByPhone.get(CUSTOMER_PHONE).getState()).isEqualTo(expected);
    }

    private OutboundWhatsAppPayload lastPayload() {
        assertThat(enqueuedPayloads).isNotEmpty();
        return enqueuedPayloads.get(enqueuedPayloads.size() - 1);
    }
}
