package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.api.WhatsAppTemplateKey;
import com.quickfix.whatsapp.api.WhatsAppTemplateResolver;
import com.quickfix.whatsapp.domain.ConversationEntity;
import com.quickfix.whatsapp.domain.ConversationState;
import com.quickfix.whatsapp.domain.OutboxStatus;
import com.quickfix.whatsapp.domain.WhatsAppOutboxMessageEntity;
import com.quickfix.whatsapp.repository.ConversationRepository;
import com.quickfix.whatsapp.repository.WhatsAppOutboxRepository;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class WhatsAppOutboxServiceTest {

    private WhatsAppOutboxRepository outboxRepository;
    private ConversationRepository conversationRepository;
    private FakeWhatsAppProvider fakeProvider;
    private WhatsAppOutboxService outboxService;
    private Map<UUID, WhatsAppOutboxMessageEntity> store;
    private final WhatsAppMenuLimitsProperties limits =
            new WhatsAppMenuLimitsProperties(3, 10, 20, 24, 72, 24, 30, 4, 3, 10);

    @BeforeEach
    void setUp() {
        store = new HashMap<>();
        outboxRepository = mock(WhatsAppOutboxRepository.class);
        conversationRepository = mock(ConversationRepository.class);
        fakeProvider = new FakeWhatsAppProvider();
        WhatsAppTemplateResolver resolver = new ConfigurableWhatsAppTemplateResolver(new WhatsAppTemplateProperties(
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
                "weekly_commission_reminder"));

        when(outboxRepository.save(any())).thenAnswer(inv -> {
            WhatsAppOutboxMessageEntity entity = inv.getArgument(0);
            store.put(entity.getId(), entity);
            return entity;
        });
        when(outboxRepository.saveAndFlush(any())).thenAnswer(inv -> {
            WhatsAppOutboxMessageEntity entity = inv.getArgument(0);
            store.put(entity.getId(), entity);
            return entity;
        });
        when(outboxRepository.saveAllAndFlush(any())).thenAnswer(inv -> {
            List<WhatsAppOutboxMessageEntity> list = inv.getArgument(0);
            for (WhatsAppOutboxMessageEntity e : list) {
                store.put(e.getId(), e);
            }
            return list;
        });
        when(outboxRepository.findById(any())).thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0))));
        when(outboxRepository.lockDuePendingForClaim(any())).thenAnswer(inv -> {
            Instant now = inv.getArgument(0);
            return store.values().stream()
                    .filter(m -> m.getStatus() == OutboxStatus.PENDING
                            && m.getProviderMessageId() == null
                            && !m.getNextRetryAt().isAfter(now))
                    .toList();
        });
        when(outboxRepository.findBySourceEventIdAndReplySeq(any(), any(Integer.class)))
                .thenAnswer(inv -> {
                    String eventId = inv.getArgument(0);
                    int seq = inv.getArgument(1);
                    return store.values().stream()
                            .filter(m -> eventId.equals(m.getSourceEventId()) && m.getReplySeq() == seq)
                            .findFirst();
                });

        WhatsAppOutboxClaimStore claimStore = new WhatsAppOutboxClaimStore(outboxRepository);
        outboxService = new WhatsAppOutboxService(
                outboxRepository,
                claimStore,
                conversationRepository,
                fakeProvider,
                resolver,
                limits,
                new WhatsAppMenuBuilder(limits),
                new ObjectMapper());
    }

    @Test
    void blocksSessionMessageOutside24hWindowButAllowsApprovedTemplate() {
        UUID convId = UUID.randomUUID();
        Instant oldInbound = Instant.now().minusSeconds(26 * 3600L);
        ConversationEntity expiredWindowConv = new ConversationEntity(
                convId,
                "+919800001111",
                "CUSTOMER",
                UUID.randomUUID(),
                ConversationState.BOOKING_CREATED,
                "en",
                oldInbound,
                oldInbound);
        when(conversationRepository.findById(convId)).thenReturn(Optional.of(expiredWindowConv));

        WhatsAppOutboxMessageEntity sessionMsg = outboxService.enqueueSessionMessage(
                convId, "+919800001111", OutboundWhatsAppPayload.text("Raw text outside window", "en"));
        WhatsAppOutboxMessageEntity templateMsg = outboxService.enqueueTemplateMessage(
                convId,
                "+919800001111",
                WhatsAppTemplateKey.BOOKING_CONFIRMED,
                "hi",
                List.of("QF-2026-1001", "Fan repair", "Azad Nagar", "10:00 IST"),
                "Booking confirmed");

        outboxService.dispatchDueMessages(Instant.now());

        assertThat(sessionMsg.getStatus()).isEqualTo(OutboxStatus.DEAD_LETTER);
        assertThat(sessionMsg.getLastError()).isEqualTo("OUTSIDE_24H_WINDOW_TEMPLATE_REQUIRED");
        assertThat(templateMsg.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(fakeProvider.getSentMessages()).hasSize(1);
        assertThat(fakeProvider.getSentMessages().get(0).payload().templateName())
                .isEqualTo("booking_confirmed");
        assertThat(fakeProvider.getSentMessages().get(0).payload().languageCode())
                .isEqualTo("hi");
    }

    @Test
    void retriesWithExponentialBackoffAndDeadLettersAfterMaxAttempts() {
        UUID convId = UUID.randomUUID();
        Instant now = Instant.now();
        ConversationEntity activeConv = new ConversationEntity(
                convId,
                "+919800002222",
                "CUSTOMER",
                UUID.randomUUID(),
                ConversationState.AWAITING_CATEGORY,
                "en",
                now,
                now.plusSeconds(1800));
        when(conversationRepository.findById(convId)).thenReturn(Optional.of(activeConv));

        WhatsAppOutboxMessageEntity msg = outboxService.enqueueSessionMessage(
                convId, "+919800002222", OutboundWhatsAppPayload.text("Hello", "en"));
        Instant t1 = msg.getNextRetryAt();

        fakeProvider.failNextAttempts(3);

        // Attempt 1 -> backoff 10s
        outboxService.dispatchDueMessages(t1);
        assertThat(msg.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(msg.getAttemptCount()).isEqualTo(1);
        assertThat(msg.getNextRetryAt()).isEqualTo(t1.plusSeconds(10));

        // Attempt 2 -> backoff 20s
        Instant t2 = t1.plusSeconds(11);
        outboxService.dispatchDueMessages(t2);
        assertThat(msg.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(msg.getAttemptCount()).isEqualTo(2);
        assertThat(msg.getNextRetryAt()).isEqualTo(t2.plusSeconds(20));

        // Attempt 3 -> maxAttempts (3) reached -> DEAD_LETTER
        outboxService.dispatchDueMessages(t2.plusSeconds(25));
        assertThat(msg.getStatus()).isEqualTo(OutboxStatus.DEAD_LETTER);
        assertThat(msg.getAttemptCount()).isEqualTo(3);
    }

    @Test
    void persistsSanitizedMetaHttpStatusAndErrorCodeInLastError() {
        UUID convId = UUID.randomUUID();
        Instant now = Instant.now();
        ConversationEntity activeConv = new ConversationEntity(
                convId,
                "+919800003333",
                "CUSTOMER",
                UUID.randomUUID(),
                ConversationState.AWAITING_LANGUAGE,
                "en",
                now,
                now.plusSeconds(1800));
        when(conversationRepository.findById(convId)).thenReturn(Optional.of(activeConv));

        WhatsAppProvider failingMetaProvider = mock(WhatsAppProvider.class);
        when(failingMetaProvider.adapterName()).thenReturn("META_CLOUD_API");
        when(failingMetaProvider.sendMessage(any(), any()))
                .thenThrow(new WhatsAppProviderException(
                        400,
                        131030,
                        null,
                        "HTTP 400 meta_code=131030: (#131030) Recipient phone number not in allowed list",
                        null));

        WhatsAppTemplateResolver resolver = new ConfigurableWhatsAppTemplateResolver(new WhatsAppTemplateProperties(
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
                "weekly_commission_reminder"));
        WhatsAppOutboxService metaOutbox = new WhatsAppOutboxService(
                outboxRepository,
                new WhatsAppOutboxClaimStore(outboxRepository),
                conversationRepository,
                failingMetaProvider,
                resolver,
                limits,
                new WhatsAppMenuBuilder(limits),
                new ObjectMapper());

        WhatsAppOutboxMessageEntity msg = metaOutbox.enqueueSessionMessage(
                convId, "+919800003333", OutboundWhatsAppPayload.text("Welcome", "en"));

        metaOutbox.dispatchDueMessages(msg.getNextRetryAt());

        assertThat(msg.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(msg.getAttemptCount()).isEqualTo(1);
        assertThat(msg.getLastError())
                .contains("HTTP 400")
                .contains("meta_code=131030")
                .contains("Recipient phone number not in allowed list");
    }

    @Test
    void preventsDuplicateEnqueueForSameEventAndDoesNotAutoRetryAmbiguousReadTimeout() {
        UUID convId = UUID.randomUUID();
        Instant now = Instant.now();
        ConversationEntity activeConv = new ConversationEntity(
                convId,
                "+919800003333",
                "CUSTOMER",
                UUID.randomUUID(),
                ConversationState.AWAITING_CATEGORY,
                "en",
                now,
                now.plusSeconds(1800));
        when(conversationRepository.findById(convId)).thenReturn(Optional.of(activeConv));

        // Duplicate enqueue with identical (sourceEventId, replySeq) returns the same row
        OutboundWhatsAppPayload payload = OutboundWhatsAppPayload.text("Choose category", "en");
        WhatsAppOutboxMessageEntity first =
                outboxService.enqueueSessionMessage(convId, "+919800003333", payload, "wamid.evt.99", 0);
        WhatsAppOutboxMessageEntity duplicate =
                outboxService.enqueueSessionMessage(convId, "+919800003333", payload, "wamid.evt.99", 0);
        assertThat(duplicate.getId()).isEqualTo(first.getId());
        assertThat(store).hasSize(1);

        // Ambiguous SocketTimeoutException must NOT auto-retry (could cause duplicate WhatsApp delivery)
        WhatsAppProvider timingOutProvider = mock(WhatsAppProvider.class);
        when(timingOutProvider.sendMessage(any(), any()))
                .thenThrow(new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out")));

        WhatsAppTemplateResolver resolver = new ConfigurableWhatsAppTemplateResolver(new WhatsAppTemplateProperties(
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
                "weekly_commission_reminder"));
        WhatsAppOutboxService timeoutOutbox = new WhatsAppOutboxService(
                outboxRepository,
                new WhatsAppOutboxClaimStore(outboxRepository),
                conversationRepository,
                timingOutProvider,
                resolver,
                limits,
                new WhatsAppMenuBuilder(limits),
                new ObjectMapper());

        Instant dispatchAt = first.getNextRetryAt();
        timeoutOutbox.dispatchDueMessages(dispatchAt);
        assertThat(first.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(first.getLastError()).isEqualTo("AMBIGUOUS_TIMEOUT_NO_AUTO_RETRY");

        // Subsequent scheduler ticks must NOT re-attempt delivery
        int secondRun = timeoutOutbox.dispatchDueMessages(dispatchAt.plusSeconds(60));
        assertThat(secondRun).isZero();
        verify(timingOutProvider, times(1)).sendMessage(any(), any());
    }

    @Test
    void rejectsAnyInteractiveOrTextPayloadViolatingMetaLimitsBeforeEnqueueing() {
        UUID convId = UUID.randomUUID();

        OutboundWhatsAppPayload overlongRow = OutboundWhatsAppPayload.list(
                "Pick issue",
                "Choose option",
                "Common issues",
                List.of(new OutboundWhatsAppPayload.InteractiveOption(
                        "iss_1", "Repair or replace lock or latch (too long)", null)),
                "en");
        assertThatThrownBy(() -> outboxService.enqueueSessionMessage(convId, "+919800004444", overlongRow))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("row title");

        OutboundWhatsAppPayload overlongButton = OutboundWhatsAppPayload.replyButtons(
                "Confirm",
                List.of(new OutboundWhatsAppPayload.InteractiveOption(
                        "btn_1", "Button label exceeding twenty characters", null)),
                "en");
        assertThatThrownBy(() -> outboxService.enqueueSessionMessage(convId, "+919800004444", overlongButton))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("button title");

        OutboundWhatsAppPayload overlongBody = OutboundWhatsAppPayload.replyButtons(
                "A".repeat(1025), List.of(new OutboundWhatsAppPayload.InteractiveOption("btn_1", "OK", null)), "en");
        assertThatThrownBy(() -> outboxService.enqueueSessionMessage(convId, "+919800004444", overlongBody))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("body text");

        assertThat(store).isEmpty();
    }
}
