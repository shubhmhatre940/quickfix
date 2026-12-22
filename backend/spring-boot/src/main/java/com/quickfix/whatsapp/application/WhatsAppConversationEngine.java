package com.quickfix.whatsapp.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.booking.api.BookingCaptureService;
import com.quickfix.booking.api.BookingLocationSource;
import com.quickfix.booking.api.BookingMediaDraftDto;
import com.quickfix.booking.api.BookingPreviewDto;
import com.quickfix.booking.api.BookingRequestDto;
import com.quickfix.booking.api.CreateBookingRequestCommand;
import com.quickfix.catalogue.api.BotCataloguePageDto;
import com.quickfix.catalogue.api.BotCatalogueService;
import com.quickfix.catalogue.api.BotCategoryDto;
import com.quickfix.catalogue.api.BotIssueDto;
import com.quickfix.catalogue.api.BotServiceDto;
import com.quickfix.dispatch.api.DispatchOfferActionService;
import com.quickfix.identity.api.ResolvedWhatsAppSenderDto;
import com.quickfix.identity.api.WhatsAppSenderLookupService;
import com.quickfix.identity.api.WhatsAppSenderRole;
import com.quickfix.shared.application.RuntimeStatusService;
import com.quickfix.whatsapp.domain.ConversationDraftContext;
import com.quickfix.whatsapp.domain.ConversationEntity;
import com.quickfix.whatsapp.domain.ConversationState;
import com.quickfix.whatsapp.domain.WhatsAppLogMasker;
import com.quickfix.whatsapp.repository.ConversationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Explicit WhatsApp conversation state machine for customer booking capture and pre-assignment cancellation.
 * Keeps WhatsApp protocol/menu handling strictly decoupled from commercial fee calculation and booking storage.
 */
@Service
public class WhatsAppConversationEngine {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppConversationEngine.class);
    private static final int CATALOGUE_FETCH_PAGE_SIZE = 50;
    private static final long OUT_OF_ORDER_TOLERANCE_SECONDS = 15L;
    private static final Pattern PINCODE_PATTERN = Pattern.compile("\\b([1-9][0-9]{5})\\b");
    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[!?.]+$");
    private static final DateTimeFormatter SLOT_FORMATTER = DateTimeFormatter.ofPattern(
                    "dd MMM yyyy, hh:mm a z", Locale.ENGLISH)
            .withZone(ZoneId.of("Asia/Kolkata"));

    private static final String BTN_LANG_EN = "lang_en";
    private static final String BTN_LANG_HI = "lang_hi";
    private static final String BTN_LANG_MR = "lang_mr";
    private static final String BTN_CANCEL = "btn_cancel";
    private static final String BTN_RESTART = "btn_restart";
    private static final String BTN_CONTINUE = "btn_continue";
    private static final String BTN_USE_SELECTED = "btn_use_selected";
    private static final String BTN_CONFIRM_BOOKING = "btn_confirm_booking";
    private static final String BTN_SCHEDULE_OPENING = "btn_schedule_opening";
    private static final String ISSUE_OTHER_ID = "iss_other";
    private static final String CAT_PREFIX = "cat_";
    private static final String SVC_PREFIX = "svc_";
    private static final String ISS_PREFIX = "iss_";

    private static final Set<String> CANCEL_KEYWORDS = Set.of(
            "cancel",
            "stop",
            "abort",
            "cancel booking",
            "रद्द",
            "बंद",
            "बुकिंग रद्द करें",
            "रद्द करा",
            "बुकिंग रद्द करा");
    private static final Set<String> RESTART_KEYWORDS =
            Set.of("hi", "hello", "hey", "start", "restart", "menu", "नमस्ते", "नमस्कार", "मेनू", "शुरू", "पुन्हा");
    private static final Set<String> RETRY_KEYWORDS = Set.of("retry", "दोबारा", "पुन्हा प्रयत्न");
    private static final Set<String> ACCEPT_KEYWORDS = Set.of("accept", "accept offer", "स्वीकार", "स्वीकारा");
    private static final Set<String> DECLINE_KEYWORDS =
            Set.of("decline", "decline offer", "reject", "अस्वीकार", "नाकारा");

    private final ConversationRepository conversationRepository;
    private final WhatsAppSenderLookupService senderLookupService;
    private final BotCatalogueService botCatalogueService;
    private final BookingCaptureService bookingCaptureService;
    private final DispatchOfferActionService dispatchOfferActionService;
    private final WhatsAppProvider provider;
    private final WhatsAppOutboxService outboxService;
    private final WhatsAppMenuBuilder menuBuilder;
    private final WhatsAppMessageLocalizer localizer;
    private final WhatsAppMenuLimitsProperties limits;
    private final RuntimeStatusService runtimeStatusService;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ThreadLocal<ReplyCursor> replyCursor = new ThreadLocal<>();

    @SuppressWarnings("checkstyle:ParameterNumber")
    public WhatsAppConversationEngine(
            ConversationRepository conversationRepository,
            WhatsAppSenderLookupService senderLookupService,
            BotCatalogueService botCatalogueService,
            BookingCaptureService bookingCaptureService,
            DispatchOfferActionService dispatchOfferActionService,
            WhatsAppProvider provider,
            WhatsAppOutboxService outboxService,
            WhatsAppMenuBuilder menuBuilder,
            WhatsAppMessageLocalizer localizer,
            WhatsAppMenuLimitsProperties limits,
            RuntimeStatusService runtimeStatusService,
            ObjectMapper objectMapper,
            Clock clock) {
        this.conversationRepository = conversationRepository;
        this.senderLookupService = senderLookupService;
        this.botCatalogueService = botCatalogueService;
        this.bookingCaptureService = bookingCaptureService;
        this.dispatchOfferActionService = dispatchOfferActionService;
        this.provider = provider;
        this.outboxService = outboxService;
        this.menuBuilder = menuBuilder;
        this.localizer = localizer;
        this.limits = limits;
        this.runtimeStatusService = runtimeStatusService;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public enum HandlingOutcome {
        PROCESSED,
        IGNORED_OUT_OF_ORDER
    }

    @Transactional
    public HandlingOutcome handleInboundMessage(MetaWebhookParser.ParsedWebhookEvent event) {
        replyCursor.set(new ReplyCursor(event.providerEventId()));
        try {
            return handleInboundMessageInternal(event);
        } finally {
            replyCursor.remove();
        }
    }

    private HandlingOutcome handleInboundMessageInternal(MetaWebhookParser.ParsedWebhookEvent event) {
        Instant now = clock.instant();
        ResolvedWhatsAppSenderDto sender =
                senderLookupService.resolveOrRegisterSender(event.senderPhoneE164(), event.profileName());
        String maskedSender = WhatsAppLogMasker.maskPhone(sender.phoneE164());

        ConversationEntity conversation = conversationRepository
                .findByPhoneE164ForUpdate(sender.phoneE164())
                .orElseGet(() -> conversationRepository.saveAndFlush(new ConversationEntity(
                        UUID.randomUUID(),
                        sender.phoneE164(),
                        sender.role().name(),
                        sender.customerId(),
                        ConversationState.IDLE,
                        sender.preferredLanguage(),
                        now,
                        nextExpiry(now))));

        // Compare Meta's per-sender message timestamp safely with clock-skew tolerance so a
        // genuine new customer message is never dropped due to small edge-server clock differences.
        if (isGenuinelyOutOfOrder(event.eventTimestamp(), conversation.getLastInboundEventTs())) {
            LOGGER.warn(
                    "WhatsApp inbound message ignored (no reply): eventId={}, sender={}, reason=OUT_OF_ORDER_TIMESTAMP"
                            + " (eventTs={}, lastInboundEventTs={}, toleranceSeconds={})",
                    event.providerEventId(),
                    maskedSender,
                    event.eventTimestamp(),
                    conversation.getLastInboundEventTs(),
                    OUT_OF_ORDER_TOLERANCE_SECONDS);
            return HandlingOutcome.IGNORED_OUT_OF_ORDER;
        }

        conversation.syncRoleAndCustomer(sender.role().name(), sender.customerId());
        conversation.touchInbound(now, event.eventTimestamp());
        LOGGER.info(
                "WhatsApp sender resolved: sender={}, role={}, state={}",
                maskedSender,
                sender.role(),
                conversation.getState());

        MetaWebhookParser.InboundMessagePayload input = event.message();
        String interactiveId = normalizeToken(input.interactiveId());
        String textNormalized = normalizeToken(input.text());

        // Enforce server-resolved role strictly; never trust chat text claims
        if (sender.role() == WhatsAppSenderRole.TECHNICIAN) {
            if (handleTechnicianOfferAction(conversation, sender, interactiveId, textNormalized)) {
                conversationRepository.save(conversation);
                return HandlingOutcome.PROCESSED;
            }
            String msg = prefixTestMode(
                    conversation.getLanguage(),
                    localizer.get(conversation.getLanguage(), "role.technician", safeName(sender.displayName())));
            enqueueReply(conversation, menuBuilder.buildText(msg, conversation.getLanguage()));
            conversationRepository.save(conversation);
            return HandlingOutcome.PROCESSED;
        }
        if (sender.role() == WhatsAppSenderRole.ADMIN) {
            String msg = prefixTestMode(
                    conversation.getLanguage(),
                    localizer.get(conversation.getLanguage(), "role.admin", safeName(sender.displayName())));
            enqueueReply(conversation, menuBuilder.buildText(msg, conversation.getLanguage()));
            conversationRepository.save(conversation);
            return HandlingOutcome.PROCESSED;
        }

        ConversationDraftContext ctx = readContext(conversation.getContextJson());

        // 0. Customer "retry" restarts a NO_TECHNICIAN booking cleanly (FD-17)
        if (RETRY_KEYWORDS.contains(stripTrailingPunctuation(textNormalized))) {
            handleCustomerRetry(conversation, sender);
            return HandlingOutcome.PROCESSED;
        }

        // 1. Global cancel path available at EVERY state (including expired drafts and active bookings)
        if (isCancelCommand(interactiveId, textNormalized)) {
            handleCancel(conversation, sender, ctx, now);
            return HandlingOutcome.PROCESSED;
        }

        // 2. Global restart keywords ("hi", "hello", "restart", "menu", "start", etc.) reset from ANY state
        if (isRestartCommand(interactiveId, textNormalized)) {
            startFreshFlow(conversation, now);
            return HandlingOutcome.PROCESSED;
        }

        // 3. Session timeout check on in-progress booking draft for non-restart/non-cancel messages
        if (isDraftState(conversation.getState()) && conversation.isExpired(now)) {
            LOGGER.info("Conversation expired for sender {}; resetting to language selection", maskedSender);
            ConversationDraftContext fresh = new ConversationDraftContext();
            conversation.transition(ConversationState.AWAITING_LANGUAGE, writeContext(fresh), now, nextExpiry(now));
            conversationRepository.save(conversation);
            String expiredNotice = localizer.get(conversation.getLanguage(), "session.expired")
                    + "\n\n"
                    + localizer.get(conversation.getLanguage(), "welcome.language");
            sendLanguagePrompt(conversation, expiredNotice);
            return HandlingOutcome.PROCESSED;
        }

        // 4. Finished/cancelled/idle conversations always start fresh on the next customer message
        if (conversation.getState() == ConversationState.IDLE
                || conversation.getState() == ConversationState.BOOKING_CREATED
                || conversation.getState() == ConversationState.CANCELLED) {
            startFreshFlow(conversation, now);
            return HandlingOutcome.PROCESSED;
        }

        switch (conversation.getState()) {
            case AWAITING_LANGUAGE -> handleLanguageSelection(conversation, sender, interactiveId, textNormalized, now);
            case AWAITING_CATEGORY -> handleCategorySelection(conversation, ctx, interactiveId, textNormalized, now);
            case AWAITING_SUB_SERVICE -> handleSubServiceSelection(
                    conversation, ctx, interactiveId, textNormalized, now);
            case AWAITING_ISSUE_SELECTION -> handleIssueSelection(
                    conversation, ctx, interactiveId, textNormalized, now);
            case AWAITING_ISSUE_DESCRIPTION -> handleIssueDescription(
                    conversation, ctx, interactiveId, input.text(), now);
            case AWAITING_MEDIA -> handleMediaStep(conversation, ctx, input, interactiveId, textNormalized, now);
            case AWAITING_LOCATION -> handleLocationStep(conversation, ctx, input, now);
            case AWAITING_OPERATING_HOURS_CHOICE -> handleOffHoursChoice(
                    conversation, ctx, interactiveId, textNormalized, now);
            case AWAITING_CONFIRMATION -> handleConfirmation(
                    conversation, sender, ctx, interactiveId, textNormalized, now);
            default -> startFreshFlow(conversation, now);
        }
        return HandlingOutcome.PROCESSED;
    }

    static boolean isGenuinelyOutOfOrder(Instant eventTimestamp, Instant lastInboundEventTs) {
        if (eventTimestamp == null || lastInboundEventTs == null) {
            return false;
        }
        return eventTimestamp.isBefore(lastInboundEventTs.minusSeconds(OUT_OF_ORDER_TOLERANCE_SECONDS));
    }

    private void startFreshFlow(ConversationEntity conversation, Instant now) {
        ConversationDraftContext fresh = new ConversationDraftContext();
        conversation.transition(ConversationState.AWAITING_LANGUAGE, writeContext(fresh), now, nextExpiry(now));
        conversationRepository.save(conversation);
        sendLanguagePrompt(conversation, localizer.get(conversation.getLanguage(), "welcome.language"));
    }

    private void sendLanguagePrompt(ConversationEntity conversation, String bodyText) {
        String lang = conversation.getLanguage();
        List<WhatsAppMenuBuilder.MenuChoice> choices = List.of(
                new WhatsAppMenuBuilder.MenuChoice(BTN_LANG_EN, localizer.get(lang, "btn.lang.en"), null),
                new WhatsAppMenuBuilder.MenuChoice(BTN_LANG_HI, localizer.get(lang, "btn.lang.hi"), null),
                new WhatsAppMenuBuilder.MenuChoice(BTN_LANG_MR, localizer.get(lang, "btn.lang.mr"), null));
        OutboundWhatsAppPayload menu = menuBuilder.buildMenu(
                prefixTestMode(lang, bodyText),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.categories.title"),
                choices,
                0,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, menu);
    }

    private void handleLanguageSelection(
            ConversationEntity conversation,
            ResolvedWhatsAppSenderDto sender,
            String interactiveId,
            String textNormalized,
            Instant now) {
        String selectedLang = resolveLanguageChoice(interactiveId, textNormalized);
        if (selectedLang == null) {
            String combined = localizer.get(conversation.getLanguage(), "invalid.input")
                    + "\n\n"
                    + localizer.get(conversation.getLanguage(), "welcome.language");
            sendLanguagePrompt(conversation, combined);
            return;
        }
        conversation.updateLanguage(selectedLang, now);
        senderLookupService.updateCustomerPreferredLanguage(sender.customerId(), selectedLang);
        ConversationDraftContext ctx = new ConversationDraftContext();
        ctx.setMenuPage(0);
        conversation.transition(ConversationState.AWAITING_CATEGORY, writeContext(ctx), now, nextExpiry(now));
        conversationRepository.save(conversation);
        sendCategoryMenu(conversation, 0);
    }

    private void handleCategorySelection(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            String interactiveId,
            String textNormalized,
            Instant now) {
        // Ignore stale duplicate tap on the already-selected language button from the previous step
        if (isDuplicateLanguageTap(interactiveId, conversation.getLanguage())) {
            LOGGER.info("Ignoring duplicate language button tap in AWAITING_CATEGORY state");
            return;
        }
        if (WhatsAppMenuBuilder.NEXT_PAGE_ID.equals(interactiveId) || "next".equals(textNormalized)) {
            ctx.setMenuPage(ctx.getMenuPage() + 1);
            conversation.transition(ConversationState.AWAITING_CATEGORY, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendCategoryMenu(conversation, ctx.getMenuPage());
            return;
        }
        if (WhatsAppMenuBuilder.PREV_PAGE_ID.equals(interactiveId) || "previous".equals(textNormalized)) {
            ctx.setMenuPage(Math.max(0, ctx.getMenuPage() - 1));
            conversation.transition(ConversationState.AWAITING_CATEGORY, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendCategoryMenu(conversation, ctx.getMenuPage());
            return;
        }

        List<BotCategoryDto> categories = fetchAllActiveCategories(conversation.getLanguage());
        BotCategoryDto matched = matchCategory(categories, interactiveId, textNormalized);
        if (matched == null) {
            sendCategoryMenu(conversation, ctx.getMenuPage(), true);
            return;
        }
        ctx.setCategoryId(matched.id());
        ctx.setCategoryLabel(matched.label());
        ctx.setMenuPage(0);
        conversation.transition(ConversationState.AWAITING_SUB_SERVICE, writeContext(ctx), now, nextExpiry(now));
        conversationRepository.save(conversation);
        sendSubServiceMenu(conversation, matched, 0);
    }

    private void handleSubServiceSelection(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            String interactiveId,
            String textNormalized,
            Instant now) {
        // Ignore stale duplicate tap on the already-selected category button from the previous step
        if (ctx.getCategoryId() != null && (CAT_PREFIX + ctx.getCategoryId()).equalsIgnoreCase(interactiveId)) {
            LOGGER.info("Ignoring duplicate category button tap in AWAITING_SUB_SERVICE state");
            return;
        }
        BotCategoryDto category = fetchCategoryById(conversation.getLanguage(), ctx.getCategoryId());
        if (category == null
                || category.services() == null
                || category.services().isEmpty()) {
            sendNoServicesAndReset(conversation, now);
            return;
        }
        if (WhatsAppMenuBuilder.NEXT_PAGE_ID.equals(interactiveId) || "next".equals(textNormalized)) {
            ctx.setMenuPage(ctx.getMenuPage() + 1);
            conversation.transition(ConversationState.AWAITING_SUB_SERVICE, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendSubServiceMenu(conversation, category, ctx.getMenuPage());
            return;
        }
        if (WhatsAppMenuBuilder.PREV_PAGE_ID.equals(interactiveId) || "previous".equals(textNormalized)) {
            ctx.setMenuPage(Math.max(0, ctx.getMenuPage() - 1));
            conversation.transition(ConversationState.AWAITING_SUB_SERVICE, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendSubServiceMenu(conversation, category, ctx.getMenuPage());
            return;
        }

        BotServiceDto matched = matchService(category.services(), interactiveId, textNormalized);
        if (matched == null) {
            sendSubServiceMenu(conversation, category, ctx.getMenuPage(), true);
            return;
        }
        ctx.setServiceId(matched.id());
        ctx.setServiceLabel(matched.label());
        ctx.setMenuPage(0);

        if (matched.issues() == null || matched.issues().isEmpty()) {
            conversation.transition(
                    ConversationState.AWAITING_ISSUE_DESCRIPTION, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            enqueueText(conversation, localizer.get(conversation.getLanguage(), "prompt.description.required"));
            return;
        }

        conversation.transition(ConversationState.AWAITING_ISSUE_SELECTION, writeContext(ctx), now, nextExpiry(now));
        conversationRepository.save(conversation);
        sendIssueMenu(conversation, matched, 0);
    }

    private void handleIssueSelection(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            String interactiveId,
            String textNormalized,
            Instant now) {
        if (ctx.getServiceId() != null && (SVC_PREFIX + ctx.getServiceId()).equalsIgnoreCase(interactiveId)) {
            LOGGER.info("Ignoring duplicate sub-service tap in AWAITING_ISSUE_SELECTION state");
            return;
        }
        BotServiceDto service = fetchServiceById(conversation.getLanguage(), ctx.getCategoryId(), ctx.getServiceId());
        if (service == null) {
            sendNoServicesAndReset(conversation, now);
            return;
        }
        if (WhatsAppMenuBuilder.NEXT_PAGE_ID.equals(interactiveId) || "next".equals(textNormalized)) {
            ctx.setMenuPage(ctx.getMenuPage() + 1);
            conversation.transition(
                    ConversationState.AWAITING_ISSUE_SELECTION, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendIssueMenu(conversation, service, ctx.getMenuPage());
            return;
        }
        if (WhatsAppMenuBuilder.PREV_PAGE_ID.equals(interactiveId) || "previous".equals(textNormalized)) {
            ctx.setMenuPage(Math.max(0, ctx.getMenuPage() - 1));
            conversation.transition(
                    ConversationState.AWAITING_ISSUE_SELECTION, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendIssueMenu(conversation, service, ctx.getMenuPage());
            return;
        }

        if (ISSUE_OTHER_ID.equals(interactiveId) || "other".equals(textNormalized)) {
            ctx.setIssueTypeId(null);
            ctx.setIssueLabel(null);
            conversation.transition(
                    ConversationState.AWAITING_ISSUE_DESCRIPTION, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            enqueueText(conversation, localizer.get(conversation.getLanguage(), "prompt.description.required"));
            return;
        }

        BotIssueDto matched = matchIssue(service.issues(), interactiveId, textNormalized);
        if (matched == null) {
            sendIssueMenu(conversation, service, ctx.getMenuPage(), true);
            return;
        }
        ctx.setIssueTypeId(matched.id());
        ctx.setIssueLabel(matched.label());
        conversation.transition(ConversationState.AWAITING_ISSUE_DESCRIPTION, writeContext(ctx), now, nextExpiry(now));
        conversationRepository.save(conversation);

        String lang = conversation.getLanguage();
        String prompt = localizer.get(lang, "prompt.description.optional", matched.label());
        OutboundWhatsAppPayload payload = menuBuilder.buildMenu(
                prefixTestMode(lang, prompt),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.issues.title"),
                List.of(
                        new WhatsAppMenuBuilder.MenuChoice(BTN_USE_SELECTED, localizer.get(lang, "btn.continue"), null),
                        new WhatsAppMenuBuilder.MenuChoice(BTN_CANCEL, localizer.get(lang, "btn.cancel"), null)),
                0,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, payload);
    }

    private void handleIssueDescription(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            String interactiveId,
            String rawText,
            Instant now) {
        String normalized = normalizeToken(rawText);
        if ((BTN_USE_SELECTED.equals(interactiveId) || "skip".equals(normalized) || "continue".equals(normalized))
                && ctx.getIssueLabel() != null
                && !ctx.getIssueLabel().isBlank()) {
            ctx.setIssueDescription(ctx.getIssueLabel());
        } else if (rawText != null && rawText.trim().length() >= 3) {
            String trimmed = rawText.trim();
            ctx.setIssueDescription(trimmed.length() > 1000 ? trimmed.substring(0, 1000) : trimmed);
        } else {
            enqueueText(conversation, localizer.get(conversation.getLanguage(), "prompt.description.required"));
            return;
        }

        conversation.transition(ConversationState.AWAITING_MEDIA, writeContext(ctx), now, nextExpiry(now));
        conversationRepository.save(conversation);
        sendMediaPrompt(
                conversation,
                localizer.get(conversation.getLanguage(), "prompt.media", limits.maxMediaItemsPerRequest()));
    }

    private void handleMediaStep(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            MetaWebhookParser.InboundMessagePayload input,
            String interactiveId,
            String textNormalized,
            Instant now) {
        String lang = conversation.getLanguage();
        if (BTN_CONTINUE.equals(interactiveId)
                || "skip".equals(textNormalized)
                || "done".equals(textNormalized)
                || "continue".equals(textNormalized)
                || "next".equals(textNormalized)) {
            conversation.transition(ConversationState.AWAITING_LOCATION, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            enqueueText(conversation, localizer.get(lang, "prompt.location"));
            return;
        }

        if ("IMAGE".equals(input.kind()) || "VIDEO".equals(input.kind())) {
            if (ctx.getMedia().size() >= limits.maxMediaItemsPerRequest()) {
                sendMediaPrompt(
                        conversation, localizer.get(lang, "prompt.media.limit", limits.maxMediaItemsPerRequest()));
                return;
            }
            try {
                WhatsAppProvider.DownloadedWhatsAppMedia downloaded =
                        provider.downloadMedia(input.mediaId(), input.mediaMimeType());
                BookingMediaDraftDto stored = bookingCaptureService.storeCustomerMedia(
                        input.kind(), input.mediaId(), downloaded.contentType(), downloaded.bytes());
                ctx.getMedia().add(stored);
                conversation.transition(ConversationState.AWAITING_MEDIA, writeContext(ctx), now, nextExpiry(now));
                conversationRepository.save(conversation);
                sendMediaPrompt(
                        conversation,
                        localizer.get(
                                lang, "prompt.media.saved", ctx.getMedia().size(), limits.maxMediaItemsPerRequest()));
            } catch (RuntimeException ex) {
                LOGGER.warn(
                        "Rejected or failed media attachment during booking capture: {}",
                        ex.getClass().getSimpleName());
                sendMediaPrompt(conversation, localizer.get(lang, "prompt.media.invalid"));
            }
            return;
        }

        sendMediaPrompt(conversation, localizer.get(lang, "prompt.media", limits.maxMediaItemsPerRequest()));
    }

    private void handleLocationStep(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            MetaWebhookParser.InboundMessagePayload input,
            Instant now) {
        String lang = conversation.getLanguage();
        if ("LOCATION".equals(input.kind()) && input.latitude() != null && input.longitude() != null) {
            if (input.latitude() < -90.0
                    || input.latitude() > 90.0
                    || input.longitude() < -180.0
                    || input.longitude() > 180.0) {
                enqueueText(conversation, localizer.get(lang, "prompt.location"));
                return;
            }
            ctx.setLocationSource(BookingLocationSource.WHATSAPP_PIN);
            ctx.setLatitude(input.latitude());
            ctx.setLongitude(input.longitude());
            String label = buildLocationPinLabel(input.locationName(), input.locationAddress());
            ctx.setAddressLine(label);
            ctx.setLandmark(input.locationName());
            ctx.setPincode(extractPincode(label));
        } else if (input.text() != null && input.text().trim().length() >= 6) {
            String address = input.text().trim();
            ctx.setLocationSource(BookingLocationSource.MANUAL_ADDRESS);
            ctx.setLatitude(null);
            ctx.setLongitude(null);
            ctx.setAddressLine(address);
            ctx.setLandmark(address.length() > 250 ? address.substring(0, 250) : address);
            ctx.setPincode(extractPincode(address));
        } else {
            enqueueText(conversation, localizer.get(lang, "prompt.location"));
            return;
        }

        Optional<UUID> areaId = bookingCaptureService.resolveMatchingServiceArea(
                ctx.getLatitude(), ctx.getLongitude(), ctx.getAddressLine());
        ctx.setServiceAreaId(areaId.orElse(null));

        BookingPreviewDto preview =
                bookingCaptureService.previewBooking(ctx.getServiceId(), ctx.getServiceAreaId(), now);
        ctx.setAreaName(preview.areaName());

        if (preview.outsideOperatingHours()) {
            ctx.setOutsideOperatingHours(true);
            ctx.setScheduledFor(preview.nextOpeningSlot());
            conversation.transition(
                    ConversationState.AWAITING_OPERATING_HOURS_CHOICE, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendOffHoursPrompt(conversation, preview);
            return;
        }

        ctx.setOutsideOperatingHours(false);
        ctx.setScheduledFor(null);
        conversation.transition(ConversationState.AWAITING_CONFIRMATION, writeContext(ctx), now, nextExpiry(now));
        conversationRepository.save(conversation);
        sendConfirmationPrompt(conversation, ctx, preview);
    }

    private void handleOffHoursChoice(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            String interactiveId,
            String textNormalized,
            Instant now) {
        if (BTN_SCHEDULE_OPENING.equals(interactiveId)
                || "yes".equals(textNormalized)
                || "schedule".equals(textNormalized)) {
            BookingPreviewDto preview =
                    bookingCaptureService.previewBooking(ctx.getServiceId(), ctx.getServiceAreaId(), now);
            ctx.setOutsideOperatingHours(true);
            if (ctx.getScheduledFor() == null) {
                ctx.setScheduledFor(preview.nextOpeningSlot());
            }
            conversation.transition(ConversationState.AWAITING_CONFIRMATION, writeContext(ctx), now, nextExpiry(now));
            conversationRepository.save(conversation);
            sendConfirmationPrompt(conversation, ctx, preview);
            return;
        }
        BookingPreviewDto preview =
                bookingCaptureService.previewBooking(ctx.getServiceId(), ctx.getServiceAreaId(), now);
        sendOffHoursPrompt(conversation, preview, true);
    }

    private void handleConfirmation(
            ConversationEntity conversation,
            ResolvedWhatsAppSenderDto sender,
            ConversationDraftContext ctx,
            String interactiveId,
            String textNormalized,
            Instant now) {
        if (!(BTN_CONFIRM_BOOKING.equals(interactiveId)
                || "confirm".equals(textNormalized)
                || "confirm booking".equals(textNormalized)
                || "yes".equals(textNormalized))) {
            BookingPreviewDto preview =
                    bookingCaptureService.previewBooking(ctx.getServiceId(), ctx.getServiceAreaId(), now);
            sendConfirmationPrompt(conversation, ctx, preview, true);
            return;
        }

        BookingRequestDto created = bookingCaptureService.createServiceRequest(new CreateBookingRequestCommand(
                sender.customerId(),
                ctx.getCategoryId(),
                ctx.getServiceId(),
                ctx.getIssueTypeId(),
                ctx.getIssueDescription(),
                conversation.getLanguage(),
                ctx.getLocationSource(),
                ctx.getAddressLine(),
                ctx.getLandmark(),
                ctx.getPincode(),
                ctx.getLatitude(),
                ctx.getLongitude(),
                ctx.getServiceAreaId(),
                ctx.getScheduledFor(),
                ctx.isOutsideOperatingHours(),
                ctx.getMedia()));

        // Finished booking returns conversation to IDLE so the next message starts fresh,
        // while keeping activeBookingId so an immediate "Cancel booking" tap still cancels it.
        ConversationDraftContext idleCtx = new ConversationDraftContext();
        idleCtx.setActiveBookingId(created.id());
        idleCtx.setActiveBookingCode(created.bookingCode());
        conversation.transition(ConversationState.IDLE, writeContext(idleCtx), now, nextExpiry(now));
        conversationRepository.save(conversation);

        String lang = conversation.getLanguage();
        String locationSummary = !created.areaName().isBlank() ? created.areaName() : safeLocationDisplay(ctx);
        String placeholderTag = created.visitFeeIsPlaceholder() ? localizer.get(lang, "visitfee.placeholder.tag") : "";
        String body = localizer.get(
                lang,
                "booking.created",
                created.bookingCode(),
                ctx.getServiceLabel() != null ? ctx.getServiceLabel() : created.serviceName(),
                locationSummary,
                formatRupees(created.visitFeePaise()),
                placeholderTag);
        OutboundWhatsAppPayload msg = menuBuilder.buildMenu(
                prefixTestMode(lang, body),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.categories.title"),
                List.of(new WhatsAppMenuBuilder.MenuChoice(
                        BTN_CANCEL, localizer.get(lang, "btn.cancel.booking"), null)),
                0,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, msg);
    }

    private void handleCancel(
            ConversationEntity conversation,
            ResolvedWhatsAppSenderDto sender,
            ConversationDraftContext ctx,
            Instant now) {
        String lang = conversation.getLanguage();
        boolean cancellingDraft = isDraftState(conversation.getState());
        UUID bookingToCancel = cancellingDraft ? null : ctx.getActiveBookingId();
        if (!cancellingDraft && bookingToCancel == null) {
            bookingToCancel = bookingCaptureService
                    .findLatestCancellableRequestForCustomer(sender.customerId())
                    .map(BookingRequestDto::id)
                    .orElse(null);
        }

        if (bookingToCancel != null) {
            BookingRequestDto cancelled = bookingCaptureService.cancelBeforeAssignment(
                    bookingToCancel, sender.customerId(), "Customer cancelled via WhatsApp before assignment");
            conversation.transition(
                    ConversationState.IDLE, writeContext(new ConversationDraftContext()), now, nextExpiry(now));
            conversationRepository.save(conversation);
            enqueueText(conversation, localizer.get(lang, "booking.cancelled", cancelled.bookingCode()));
            return;
        }

        conversation.transition(
                ConversationState.IDLE, writeContext(new ConversationDraftContext()), now, nextExpiry(now));
        conversationRepository.save(conversation);
        enqueueText(conversation, localizer.get(lang, "draft.cancelled"));
    }

    private void sendCategoryMenu(ConversationEntity conversation, int page) {
        sendCategoryMenu(conversation, page, false);
    }

    private void sendCategoryMenu(ConversationEntity conversation, int page, boolean prefixInvalid) {
        String lang = conversation.getLanguage();
        List<BotCategoryDto> categories = fetchAllActiveCategories(lang);
        if (categories.isEmpty()) {
            sendNoServicesAndReset(conversation, clock.instant());
            return;
        }
        List<WhatsAppMenuBuilder.MenuChoice> choices = categories.stream()
                .map(c -> new WhatsAppMenuBuilder.MenuChoice(CAT_PREFIX + c.id(), c.label(), null))
                .toList();
        String prompt = prefixInvalid
                ? localizer.get(lang, "invalid.input") + "\n\n" + localizer.get(lang, "prompt.category")
                : localizer.get(lang, "prompt.category");
        OutboundWhatsAppPayload menu = menuBuilder.buildMenu(
                prefixTestMode(lang, prompt),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.categories.title"),
                choices,
                page,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, menu);
    }

    private void sendSubServiceMenu(ConversationEntity conversation, BotCategoryDto category, int page) {
        sendSubServiceMenu(conversation, category, page, false);
    }

    private void sendSubServiceMenu(
            ConversationEntity conversation, BotCategoryDto category, int page, boolean prefixInvalid) {
        String lang = conversation.getLanguage();
        List<WhatsAppMenuBuilder.MenuChoice> choices = category.services().stream()
                .map(s -> new WhatsAppMenuBuilder.MenuChoice(SVC_PREFIX + s.id(), s.label(), null))
                .toList();
        String prompt = prefixInvalid
                ? localizer.get(lang, "invalid.input")
                        + "\n\n"
                        + localizer.get(lang, "prompt.subservice", category.label())
                : localizer.get(lang, "prompt.subservice", category.label());
        OutboundWhatsAppPayload menu = menuBuilder.buildMenu(
                prefixTestMode(lang, prompt),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.services.title"),
                choices,
                page,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, menu);
    }

    private void sendIssueMenu(ConversationEntity conversation, BotServiceDto service, int page) {
        sendIssueMenu(conversation, service, page, false);
    }

    private void sendIssueMenu(
            ConversationEntity conversation, BotServiceDto service, int page, boolean prefixInvalid) {
        String lang = conversation.getLanguage();
        List<WhatsAppMenuBuilder.MenuChoice> choices = new ArrayList<>();
        for (BotIssueDto issue : service.issues()) {
            choices.add(new WhatsAppMenuBuilder.MenuChoice(ISS_PREFIX + issue.id(), issue.label(), null));
        }
        choices.add(new WhatsAppMenuBuilder.MenuChoice(ISSUE_OTHER_ID, localizer.get(lang, "btn.other.issue"), null));
        String prompt = prefixInvalid
                ? localizer.get(lang, "invalid.input") + "\n\n" + localizer.get(lang, "prompt.issue", service.label())
                : localizer.get(lang, "prompt.issue", service.label());
        OutboundWhatsAppPayload menu = menuBuilder.buildMenu(
                prefixTestMode(lang, prompt),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.issues.title"),
                choices,
                page,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, menu);
    }

    private void sendMediaPrompt(ConversationEntity conversation, String bodyText) {
        String lang = conversation.getLanguage();
        OutboundWhatsAppPayload menu = menuBuilder.buildMenu(
                prefixTestMode(lang, bodyText),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.categories.title"),
                List.of(
                        new WhatsAppMenuBuilder.MenuChoice(
                                BTN_CONTINUE, localizer.get(lang, "btn.skip.continue"), null),
                        new WhatsAppMenuBuilder.MenuChoice(BTN_CANCEL, localizer.get(lang, "btn.cancel"), null)),
                0,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, menu);
    }

    private void sendOffHoursPrompt(ConversationEntity conversation, BookingPreviewDto preview) {
        sendOffHoursPrompt(conversation, preview, false);
    }

    private void sendOffHoursPrompt(ConversationEntity conversation, BookingPreviewDto preview, boolean prefixInvalid) {
        String lang = conversation.getLanguage();
        String slotText = preview.nextOpeningSlot() != null ? SLOT_FORMATTER.format(preview.nextOpeningSlot()) : "";
        String baseBody = localizer.get(lang, "prompt.offhours", preview.operatingHoursSummary(), slotText);
        String body = prefixInvalid ? localizer.get(lang, "invalid.input") + "\n\n" + baseBody : baseBody;
        OutboundWhatsAppPayload menu = menuBuilder.buildMenu(
                prefixTestMode(lang, body),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.categories.title"),
                List.of(
                        new WhatsAppMenuBuilder.MenuChoice(
                                BTN_SCHEDULE_OPENING, localizer.get(lang, "btn.schedule.opening"), null),
                        new WhatsAppMenuBuilder.MenuChoice(BTN_CANCEL, localizer.get(lang, "btn.cancel"), null)),
                0,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, menu);
    }

    private void sendConfirmationPrompt(
            ConversationEntity conversation, ConversationDraftContext ctx, BookingPreviewDto preview) {
        sendConfirmationPrompt(conversation, ctx, preview, false);
    }

    private void sendConfirmationPrompt(
            ConversationEntity conversation,
            ConversationDraftContext ctx,
            BookingPreviewDto preview,
            boolean prefixInvalid) {
        String lang = conversation.getLanguage();
        String serviceText = ctx.getServiceLabel() != null ? ctx.getServiceLabel() : preview.serviceName();
        String locText = !preview.areaName().isBlank() ? preview.areaName() : safeLocationDisplay(ctx);
        String placeholderTag = preview.visitFeeIsPlaceholder() ? localizer.get(lang, "visitfee.placeholder.tag") : "";
        String scheduledLine = ctx.getScheduledFor() != null
                ? localizer.get(lang, "scheduled.line", SLOT_FORMATTER.format(ctx.getScheduledFor()))
                : "";
        String baseBody = localizer.get(
                lang,
                "prompt.confirmation",
                serviceText,
                ctx.getIssueDescription(),
                locText,
                formatRupees(preview.visitFeePaise()),
                placeholderTag,
                preview.cancellationSummary(),
                scheduledLine);
        String body = prefixInvalid ? localizer.get(lang, "invalid.input") + "\n\n" + baseBody : baseBody;
        OutboundWhatsAppPayload menu = menuBuilder.buildMenu(
                prefixTestMode(lang, body),
                localizer.get(lang, "list.select.button"),
                localizer.get(lang, "list.categories.title"),
                List.of(
                        new WhatsAppMenuBuilder.MenuChoice(
                                BTN_CONFIRM_BOOKING, localizer.get(lang, "btn.confirm.booking"), null),
                        new WhatsAppMenuBuilder.MenuChoice(BTN_CANCEL, localizer.get(lang, "btn.cancel"), null)),
                0,
                localizer.get(lang, "btn.prev.page"),
                localizer.get(lang, "btn.next.page"),
                lang);
        enqueueReply(conversation, menu);
    }

    private void sendNoServicesAndReset(ConversationEntity conversation, Instant now) {
        conversation.transition(
                ConversationState.IDLE, writeContext(new ConversationDraftContext()), now, nextExpiry(now));
        conversationRepository.save(conversation);
        enqueueText(conversation, localizer.get(conversation.getLanguage(), "no.services"));
    }

    private void enqueueText(ConversationEntity conversation, String text) {
        String lang = conversation.getLanguage();
        enqueueReply(conversation, menuBuilder.buildText(prefixTestMode(lang, text), lang));
    }

    private void enqueueReply(ConversationEntity conversation, OutboundWhatsAppPayload payload) {
        ReplyCursor cursor = replyCursor.get();
        if (cursor != null && cursor.sourceEventId != null && !cursor.sourceEventId.isBlank()) {
            outboxService.enqueueSessionMessage(
                    conversation.getId(), conversation.getPhoneE164(), payload, cursor.sourceEventId, cursor.nextSeq++);
        } else {
            outboxService.enqueueSessionMessage(conversation.getId(), conversation.getPhoneE164(), payload);
        }
    }

    private boolean isDuplicateLanguageTap(String interactiveId, String currentLang) {
        if (interactiveId == null || interactiveId.isBlank()) {
            return false;
        }
        return (BTN_LANG_EN.equals(interactiveId) && "en".equalsIgnoreCase(currentLang))
                || (BTN_LANG_HI.equals(interactiveId) && "hi".equalsIgnoreCase(currentLang))
                || (BTN_LANG_MR.equals(interactiveId) && "mr".equalsIgnoreCase(currentLang));
    }

    private static final class ReplyCursor {
        private final String sourceEventId;
        private int nextSeq;

        private ReplyCursor(String sourceEventId) {
            this.sourceEventId = sourceEventId;
        }
    }

    private List<BotCategoryDto> fetchAllActiveCategories(String lang) {
        List<BotCategoryDto> all = new ArrayList<>();
        int page = 0;
        while (true) {
            BotCataloguePageDto slice =
                    botCatalogueService.getActiveCatalogue(lang, null, page, CATALOGUE_FETCH_PAGE_SIZE);
            all.addAll(slice.categories());
            page++;
            if (page >= slice.totalPages() || slice.categories().isEmpty()) {
                break;
            }
        }
        return all;
    }

    private BotCategoryDto fetchCategoryById(String lang, UUID categoryId) {
        if (categoryId == null) {
            return null;
        }
        BotCataloguePageDto slice = botCatalogueService.getActiveCatalogue(lang, categoryId, 0, 1);
        return slice.categories().isEmpty() ? null : slice.categories().get(0);
    }

    private BotServiceDto fetchServiceById(String lang, UUID categoryId, UUID serviceId) {
        BotCategoryDto category = fetchCategoryById(lang, categoryId);
        if (category == null || category.services() == null || serviceId == null) {
            return null;
        }
        return category.services().stream()
                .filter(s -> serviceId.equals(s.id()))
                .findFirst()
                .orElse(null);
    }

    private BotCategoryDto matchCategory(List<BotCategoryDto> list, String interactiveId, String textNorm) {
        if (interactiveId.startsWith(CAT_PREFIX)) {
            String rawId = interactiveId.substring(CAT_PREFIX.length());
            for (BotCategoryDto c : list) {
                if (c.id().toString().equalsIgnoreCase(rawId)) {
                    return c;
                }
            }
        }
        for (BotCategoryDto c : list) {
            if (c.label().equalsIgnoreCase(textNorm) || c.slug().equalsIgnoreCase(textNorm)) {
                return c;
            }
        }
        return matchByOneBasedIndex(list, textNorm);
    }

    private BotServiceDto matchService(List<BotServiceDto> list, String interactiveId, String textNorm) {
        if (interactiveId.startsWith(SVC_PREFIX)) {
            String rawId = interactiveId.substring(SVC_PREFIX.length());
            for (BotServiceDto s : list) {
                if (s.id().toString().equalsIgnoreCase(rawId)) {
                    return s;
                }
            }
        }
        for (BotServiceDto s : list) {
            if (s.label().equalsIgnoreCase(textNorm) || s.slug().equalsIgnoreCase(textNorm)) {
                return s;
            }
        }
        return matchByOneBasedIndex(list, textNorm);
    }

    private BotIssueDto matchIssue(List<BotIssueDto> list, String interactiveId, String textNorm) {
        if (interactiveId.startsWith(ISS_PREFIX)) {
            String rawId = interactiveId.substring(ISS_PREFIX.length());
            for (BotIssueDto i : list) {
                if (i.id().toString().equalsIgnoreCase(rawId)) {
                    return i;
                }
            }
        }
        for (BotIssueDto i : list) {
            if (i.label().equalsIgnoreCase(textNorm) || i.slug().equalsIgnoreCase(textNorm)) {
                return i;
            }
        }
        return matchByOneBasedIndex(list, textNorm);
    }

    private <T> T matchByOneBasedIndex(List<T> list, String textNorm) {
        if (!textNorm.matches("^[1-9][0-9]*$")) {
            return null;
        }
        int idx = Integer.parseInt(textNorm) - 1;
        return idx >= 0 && idx < list.size() ? list.get(idx) : null;
    }

    private String resolveLanguageChoice(String interactiveId, String textNorm) {
        if (BTN_LANG_EN.equals(interactiveId)
                || "1".equals(textNorm)
                || "en".equals(textNorm)
                || "english".equals(textNorm)) {
            return "en";
        }
        if (BTN_LANG_HI.equals(interactiveId)
                || "2".equals(textNorm)
                || "hi".equals(textNorm)
                || "hindi".equals(textNorm)
                || "हिंदी".equals(textNorm)) {
            return "hi";
        }
        if (BTN_LANG_MR.equals(interactiveId)
                || "3".equals(textNorm)
                || "mr".equals(textNorm)
                || "marathi".equals(textNorm)
                || "मराठी".equals(textNorm)) {
            return "mr";
        }
        return null;
    }

    private boolean isCancelCommand(String interactiveId, String textNorm) {
        return BTN_CANCEL.equals(interactiveId) || CANCEL_KEYWORDS.contains(stripTrailingPunctuation(textNorm));
    }

    private void handleCustomerRetry(ConversationEntity conversation, ResolvedWhatsAppSenderDto sender) {
        String lang = conversation.getLanguage();
        Optional<String> retriedCode = dispatchOfferActionService.retryCustomerNoTechnicianBooking(sender.customerId());
        if (retriedCode.isPresent()) {
            enqueueText(conversation, localizer.get(lang, "dispatch.retry.started", retriedCode.get()));
        } else {
            enqueueText(conversation, localizer.get(lang, "dispatch.retry.none"));
        }
        conversationRepository.save(conversation);
    }

    private boolean handleTechnicianOfferAction(
            ConversationEntity conversation,
            ResolvedWhatsAppSenderDto sender,
            String interactiveId,
            String textNormalized) {
        UUID technicianId = sender.userId();
        if (technicianId == null) {
            return false;
        }
        String lang = conversation.getLanguage();
        boolean isAccept = interactiveId.startsWith(WhatsAppNotificationServiceImpl.OFFER_ACCEPT_PREFIX)
                || ACCEPT_KEYWORDS.contains(stripTrailingPunctuation(textNormalized));
        boolean isDecline = interactiveId.startsWith(WhatsAppNotificationServiceImpl.OFFER_DECLINE_PREFIX)
                || DECLINE_KEYWORDS.contains(stripTrailingPunctuation(textNormalized));
        if (!isAccept && !isDecline) {
            return false;
        }

        UUID offerId = parseOfferIdFromInteractive(
                interactiveId,
                isAccept
                        ? WhatsAppNotificationServiceImpl.OFFER_ACCEPT_PREFIX
                        : WhatsAppNotificationServiceImpl.OFFER_DECLINE_PREFIX);
        if (offerId == null) {
            offerId = dispatchOfferActionService
                    .findLatestPendingOfferIdForTechnician(technicianId)
                    .orElse(null);
        }
        if (offerId == null) {
            enqueueText(conversation, localizer.get(lang, "offer.unavailable.reply"));
            return true;
        }

        DispatchOfferActionService.OfferActionOutcomeDto outcome = isAccept
                ? dispatchOfferActionService.acceptOfferFromWhatsApp(offerId, technicianId)
                : dispatchOfferActionService.declineOfferFromWhatsApp(offerId, technicianId, "Declined via WhatsApp");
        if (outcome.succeeded()) {
            String key = isAccept ? "offer.accepted.reply" : "offer.declined.reply";
            enqueueText(conversation, localizer.get(lang, key, outcome.bookingCode()));
        } else {
            enqueueText(conversation, localizer.get(lang, "offer.unavailable.reply"));
        }
        return true;
    }

    private UUID parseOfferIdFromInteractive(String interactiveId, String prefix) {
        if (interactiveId == null || !interactiveId.startsWith(prefix)) {
            return null;
        }
        try {
            return UUID.fromString(interactiveId.substring(prefix.length()));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private boolean isRestartCommand(String interactiveId, String textNorm) {
        return BTN_RESTART.equals(interactiveId) || RESTART_KEYWORDS.contains(stripTrailingPunctuation(textNorm));
    }

    private String stripTrailingPunctuation(String token) {
        if (token == null || token.isEmpty()) {
            return "";
        }
        return TRAILING_PUNCTUATION.matcher(token).replaceAll("").trim();
    }

    private boolean isDraftState(ConversationState state) {
        return state != ConversationState.IDLE
                && state != ConversationState.BOOKING_CREATED
                && state != ConversationState.CANCELLED;
    }

    private String prefixTestMode(String lang, String text) {
        if (runtimeStatusService.getRuntimeStatus().testModeBannerEnabled()) {
            return localizer.get(lang, "test.mode.prefix") + text;
        }
        return text;
    }

    private String formatRupees(long paise) {
        long rupees = paise / 100;
        long rem = Math.abs(paise % 100);
        return rem == 0 ? String.valueOf(rupees) : rupees + "." + (rem < 10 ? "0" + rem : rem);
    }

    private String buildLocationPinLabel(String name, String address) {
        if (address != null && !address.isBlank()) {
            return address.trim();
        }
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        return "WhatsApp location pin";
    }

    private String safeLocationDisplay(ConversationDraftContext ctx) {
        if (ctx.getAreaName() != null && !ctx.getAreaName().isBlank()) {
            return ctx.getAreaName();
        }
        if (ctx.getPincode() != null && !ctx.getPincode().isBlank()) {
            return "PIN " + ctx.getPincode();
        }
        return ctx.getLocationSource() == BookingLocationSource.WHATSAPP_PIN
                ? "Shared WhatsApp pin"
                : "Provided address";
    }

    private String extractPincode(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = PINCODE_PATTERN.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private Instant nextExpiry(Instant now) {
        return now.plusSeconds(limits.conversationTimeoutMinutes() * 60L);
    }

    private String normalizeToken(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    private String safeName(String displayName) {
        return displayName != null && !displayName.isBlank() ? displayName : "User";
    }

    private ConversationDraftContext readContext(String json) {
        if (json == null || json.isBlank()) {
            return new ConversationDraftContext();
        }
        try {
            return objectMapper.readValue(json, ConversationDraftContext.class);
        } catch (JsonProcessingException ex) {
            return new ConversationDraftContext();
        }
    }

    private String writeContext(ConversationDraftContext ctx) {
        try {
            return objectMapper.writeValueAsString(ctx);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialise conversation draft context", ex);
        }
    }
}
