package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WhatsAppOutboxServiceTest {

    private WhatsAppOutboxRepository outboxRepository;
    private ConversationRepository conversationRepository;
    private FakeWhatsAppProvider fakeProvider;
    private WhatsAppOutboxService outboxService;
    private final WhatsAppMenuLimitsProperties limits =
            new WhatsAppMenuLimitsProperties(3, 10, 20, 24, 72, 24, 30, 4, 3, 10);

    @BeforeEach
    void setUp() {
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
        when(outboxRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        outboxService = new WhatsAppOutboxService(
                outboxRepository, conversationRepository, fakeProvider, resolver, limits, new ObjectMapper());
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

        when(outboxRepository.findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(sessionMsg, templateMsg));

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
        when(outboxRepository.findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(msg));

        fakeProvider.failNextAttempts(3);

        // Attempt 1 -> backoff 10s
        outboxService.dispatchDueMessages(now);
        assertThat(msg.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(msg.getAttemptCount()).isEqualTo(1);
        assertThat(msg.getNextRetryAt()).isEqualTo(now.plusSeconds(10));

        // Attempt 2 -> backoff 20s
        Instant t2 = now.plusSeconds(11);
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
                outboxRepository, conversationRepository, failingMetaProvider, resolver, limits, new ObjectMapper());

        WhatsAppOutboxMessageEntity msg = metaOutbox.enqueueSessionMessage(
                convId, "+919800003333", OutboundWhatsAppPayload.text("Welcome", "en"));
        when(outboxRepository.findTop50ByStatusAndNextRetryAtLessThanEqualOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(msg));

        metaOutbox.dispatchDueMessages(now);

        assertThat(msg.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(msg.getAttemptCount()).isEqualTo(1);
        assertThat(msg.getLastError())
                .contains("HTTP 400")
                .contains("meta_code=131030")
                .contains("Recipient phone number not in allowed list");
    }
}
