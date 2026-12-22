package com.quickfix.whatsapp.application;

import com.quickfix.shared.application.RuntimeStatusService;
import com.quickfix.whatsapp.api.WhatsAppNotificationService;
import com.quickfix.whatsapp.api.WhatsAppTemplateKey;
import com.quickfix.whatsapp.domain.ConversationEntity;
import com.quickfix.whatsapp.repository.ConversationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dispatches localized (EN/HI/MR) dispatch & tracking alerts through the existing transactional
 * outbox, choosing interactive session messages inside the 24-hour customer-service window and
 * approved templates outside the window.
 */
@Service
public class WhatsAppNotificationServiceImpl implements WhatsAppNotificationService {

    public static final String OFFER_ACCEPT_PREFIX = "offer_accept_";
    public static final String OFFER_DECLINE_PREFIX = "offer_decline_";

    private final WhatsAppOutboxService outboxService;
    private final WhatsAppMessageLocalizer localizer;
    private final WhatsAppMenuBuilder menuBuilder;
    private final ConversationRepository conversationRepository;
    private final WhatsAppMenuLimitsProperties limits;
    private final RuntimeStatusService runtimeStatusService;
    private final Clock clock;

    public WhatsAppNotificationServiceImpl(
            WhatsAppOutboxService outboxService,
            WhatsAppMessageLocalizer localizer,
            WhatsAppMenuBuilder menuBuilder,
            ConversationRepository conversationRepository,
            WhatsAppMenuLimitsProperties limits,
            RuntimeStatusService runtimeStatusService,
            Clock clock) {
        this.outboxService = outboxService;
        this.localizer = localizer;
        this.menuBuilder = menuBuilder;
        this.conversationRepository = conversationRepository;
        this.limits = limits;
        this.runtimeStatusService = runtimeStatusService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void sendTechnicianOfferAlert(TechnicianOfferAlertCommand cmd) {
        if (cmd.technicianPhoneE164() == null || cmd.technicianPhoneE164().isBlank()) {
            return;
        }
        String lang = normalizeLang(cmd.languageCode());
        String placeholderTag = cmd.visitFeeIsPlaceholder() ? localizer.get(lang, "visitfee.placeholder.tag") : "";
        String body = prefixTestMode(
                lang,
                localizer.get(
                        lang,
                        "offer.alert",
                        cmd.bookingCode(),
                        safe(cmd.serviceName()),
                        safe(cmd.issueSummary()),
                        safe(cmd.localitySummary()),
                        formatRupees(cmd.visitFeePaise()),
                        placeholderTag,
                        cmd.offerWindowSeconds()));

        Optional<ConversationEntity> conv = conversationRepository.findByPhoneE164(cmd.technicianPhoneE164());
        Instant now = Instant.now(clock);
        if (isWithinWindow(conv, now)) {
            OutboundWhatsAppPayload interactive = menuBuilder.buildMenu(
                    body,
                    localizer.get(lang, "list.select.button"),
                    localizer.get(lang, "list.categories.title"),
                    List.of(
                            new WhatsAppMenuBuilder.MenuChoice(
                                    OFFER_ACCEPT_PREFIX + cmd.offerId(), localizer.get(lang, "offer.btn.accept"), null),
                            new WhatsAppMenuBuilder.MenuChoice(
                                    OFFER_DECLINE_PREFIX + cmd.offerId(),
                                    localizer.get(lang, "offer.btn.decline"),
                                    null)),
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang);
            outboxService.enqueueSessionMessage(
                    conv.map(ConversationEntity::getId).orElse(null),
                    cmd.technicianPhoneE164(),
                    interactive,
                    "offer:" + cmd.offerId(),
                    0);
        } else {
            outboxService.enqueueTemplateMessage(
                    conv.map(ConversationEntity::getId).orElse(null),
                    cmd.technicianPhoneE164(),
                    WhatsAppTemplateKey.TECHNICIAN_OFFER_ALERT,
                    lang,
                    List.of(
                            cmd.bookingCode(),
                            safe(cmd.serviceName()),
                            safe(cmd.localitySummary()),
                            "Rs " + formatRupees(cmd.visitFeePaise()),
                            cmd.offerWindowSeconds() + "s"),
                    body);
        }
    }

    @Override
    @Transactional
    public void sendCustomerDispatchSearching(CustomerDispatchSearchingCommand cmd) {
        if (isBlank(cmd.customerPhoneE164())) {
            return;
        }
        String lang = normalizeLang(cmd.languageCode());
        String body = prefixTestMode(lang, localizer.get(lang, "dispatch.searching", cmd.bookingCode()));
        enqueueCustomerMessage(
                cmd.customerPhoneE164(),
                lang,
                body,
                WhatsAppTemplateKey.BOOKING_CONFIRMED,
                List.of(cmd.bookingCode(), "Searching", "Locality", "Active"),
                "dispatch-searching:" + cmd.serviceRequestId() + ":"
                        + Instant.now(clock).toEpochMilli());
    }

    @Override
    @Transactional
    public void sendCustomerTechnicianAssigned(CustomerTechnicianAssignedCommand cmd) {
        if (isBlank(cmd.customerPhoneE164())) {
            return;
        }
        String lang = normalizeLang(cmd.languageCode());
        String body = prefixTestMode(
                lang,
                localizer.get(
                        lang,
                        "dispatch.assigned",
                        cmd.bookingCode(),
                        safe(cmd.technicianFirstName()),
                        safe(cmd.serviceName()),
                        safe(cmd.trackingUrl())));
        enqueueCustomerMessage(
                cmd.customerPhoneE164(),
                lang,
                body,
                WhatsAppTemplateKey.TECHNICIAN_ASSIGNED_TRACKING,
                List.of(
                        cmd.bookingCode(),
                        safe(cmd.technicianFirstName()),
                        safe(cmd.serviceName()),
                        safe(cmd.trackingUrl())),
                "dispatch-assigned:" + cmd.serviceRequestId() + ":"
                        + Instant.now(clock).toEpochMilli());
    }

    @Override
    @Transactional
    public void sendCustomerNoTechnician(CustomerNoTechnicianCommand cmd) {
        if (isBlank(cmd.customerPhoneE164())) {
            return;
        }
        String lang = normalizeLang(cmd.languageCode());
        String body = prefixTestMode(lang, localizer.get(lang, "dispatch.no_technician", cmd.bookingCode()));
        enqueueCustomerMessage(
                cmd.customerPhoneE164(),
                lang,
                body,
                WhatsAppTemplateKey.BOOKING_FOLLOWUP_REMINDER,
                List.of(cmd.bookingCode(), "No technician available; reply RETRY"),
                "dispatch-notech:" + cmd.serviceRequestId() + ":"
                        + Instant.now(clock).toEpochMilli());
    }

    @Override
    @Transactional
    public void sendCustomerStatusUpdate(CustomerStatusUpdateCommand cmd) {
        if (isBlank(cmd.customerPhoneE164())) {
            return;
        }
        String lang = normalizeLang(cmd.languageCode());
        String body;
        if ("EN_ROUTE".equals(cmd.status())) {
            body = prefixTestMode(
                    lang, localizer.get(lang, "dispatch.en_route", cmd.bookingCode(), safe(cmd.trackingUrl())));
        } else if ("ARRIVED".equals(cmd.status())) {
            body = prefixTestMode(
                    lang, localizer.get(lang, "dispatch.arrived", cmd.bookingCode(), safe(cmd.technicianFirstName())));
        } else if ("REASSIGNING".equals(cmd.status())) {
            body = prefixTestMode(lang, localizer.get(lang, "dispatch.reassigning", cmd.bookingCode()));
        } else {
            return;
        }
        enqueueCustomerMessage(
                cmd.customerPhoneE164(),
                lang,
                body,
                WhatsAppTemplateKey.BOOKING_FOLLOWUP_REMINDER,
                List.of(cmd.bookingCode(), cmd.status()),
                "dispatch-status:" + cmd.serviceRequestId() + ":" + cmd.status() + ":"
                        + Instant.now(clock).toEpochMilli());
    }

    private void enqueueCustomerMessage(
            String phoneE164,
            String lang,
            String body,
            WhatsAppTemplateKey fallbackTemplate,
            List<String> templateParams,
            String dedupKey) {
        Optional<ConversationEntity> conv = conversationRepository.findByPhoneE164(phoneE164);
        Instant now = Instant.now(clock);
        UUID convId = conv.map(ConversationEntity::getId).orElse(null);
        if (isWithinWindow(conv, now)) {
            outboxService.enqueueSessionMessage(convId, phoneE164, menuBuilder.buildText(body, lang), dedupKey, 0);
        } else {
            outboxService.enqueueTemplateMessage(convId, phoneE164, fallbackTemplate, lang, templateParams, body);
        }
    }

    private boolean isWithinWindow(Optional<ConversationEntity> conv, Instant now) {
        return conv.map(c -> c.isWithinCustomerServiceWindow(now, limits.customerServiceWindowHours()))
                .orElse(false);
    }

    private String prefixTestMode(String lang, String text) {
        if (!runtimeStatusService.getRuntimeStatus().testModeBannerEnabled()) {
            return text;
        }
        return localizer.get(lang, "test.mode.prefix") + text;
    }

    private String normalizeLang(String lang) {
        if (lang == null || lang.isBlank()) {
            return "en";
        }
        String lower = lang.trim().toLowerCase();
        if (lower.startsWith("hi")) {
            return "hi";
        }
        if (lower.startsWith("mr")) {
            return "mr";
        }
        return "en";
    }

    private String formatRupees(long paise) {
        if (paise % 100 == 0) {
            return String.valueOf(paise / 100);
        }
        return String.format("%d.%02d", paise / 100, Math.abs(paise % 100));
    }

    private String safe(String val) {
        return val == null ? "" : val;
    }

    private boolean isBlank(String val) {
        return val == null || val.isBlank();
    }
}
