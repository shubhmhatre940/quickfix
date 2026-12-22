package com.quickfix.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.catalogue.api.BotCataloguePageDto;
import com.quickfix.catalogue.api.BotCatalogueService;
import com.quickfix.catalogue.api.BotCategoryDto;
import com.quickfix.catalogue.api.BotIssueDto;
import com.quickfix.catalogue.api.BotServiceDto;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.shared.security.QuickFixRole;
import com.quickfix.shared.security.WebhookRateLimiter;
import com.quickfix.whatsapp.application.FakeWhatsAppProvider;
import com.quickfix.whatsapp.application.OutboundWhatsAppPayload;
import com.quickfix.whatsapp.application.WhatsAppConfigProperties;
import com.quickfix.whatsapp.application.WhatsAppMenuBuilder;
import com.quickfix.whatsapp.application.WhatsAppMessageLocalizer;
import com.quickfix.whatsapp.application.WhatsAppOutboxService;
import com.quickfix.whatsapp.domain.MetaSignatureVerifier;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class Phase4WhatsAppBookingIT extends PostgresPostgisTestBase {

    private static final String CUSTOMER_DIGITS = "919800004001";
    private static final String CUSTOMER_E164 = "+" + CUSTOMER_DIGITS;

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final WhatsAppConfigProperties whatsAppConfig;
    private final FakeWhatsAppProvider fakeProvider;
    private final WebhookRateLimiter webhookRateLimiter;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final BotCatalogueService botCatalogueService;
    private final WhatsAppMenuBuilder menuBuilder;
    private final WhatsAppMessageLocalizer localizer;
    private final WhatsAppOutboxService outboxService;

    @Autowired
    @SuppressWarnings("checkstyle:ParameterNumber")
    Phase4WhatsAppBookingIT(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            WhatsAppConfigProperties whatsAppConfig,
            FakeWhatsAppProvider fakeProvider,
            WebhookRateLimiter webhookRateLimiter,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            BotCatalogueService botCatalogueService,
            WhatsAppMenuBuilder menuBuilder,
            WhatsAppMessageLocalizer localizer,
            WhatsAppOutboxService outboxService) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.whatsAppConfig = whatsAppConfig;
        this.fakeProvider = fakeProvider;
        this.webhookRateLimiter = webhookRateLimiter;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
        this.botCatalogueService = botCatalogueService;
        this.menuBuilder = menuBuilder;
        this.localizer = localizer;
        this.outboxService = outboxService;
    }

    @BeforeEach
    void setUp() {
        cleanPhase4State();
    }

    @AfterEach
    void tearDown() {
        cleanPhase4State();
    }

    private void cleanPhase4State() {
        fakeProvider.clear();
        webhookRateLimiter.resetAll();
        jdbcTemplate.execute("DELETE FROM whatsapp_outbox_messages");
        jdbcTemplate.execute("DELETE FROM webhook_events");
        jdbcTemplate.execute("DELETE FROM conversations");
        jdbcTemplate.execute("DELETE FROM service_request_media");
        jdbcTemplate.execute("DELETE FROM service_requests");
        jdbcTemplate.execute("DELETE FROM customer_addresses");
        jdbcTemplate.execute("DELETE FROM customers");
        jdbcTemplate.execute("DELETE FROM audit_logs");
        userRepository.deleteAll();
    }

    @Test
    void enforcesWebhookVerificationSignatureSecurityAndKeepsOtherRoutesDenied() throws Exception {
        // GET verification rejects missing query parameters (e.g. direct browser visit)
        mockMvc.perform(get("/api/webhooks/whatsapp"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_VERIFY_TOKEN"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("hub.mode")));

        // GET verification rejects invalid verify token
        mockMvc.perform(get("/api/webhooks/whatsapp")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "wrong-token")
                        .param("hub.challenge", "challenge-123"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_VERIFY_TOKEN"));

        // GET verification rejects valid token with surrounding whitespace (exact match required)
        mockMvc.perform(get("/api/webhooks/whatsapp")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", " " + whatsAppConfig.webhookVerifyToken() + " ")
                        .param("hub.challenge", "challenge-123"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_VERIFY_TOKEN"));

        // GET verification echoes hub.challenge when token matches WHATSAPP_WEBHOOK_VERIFY_TOKEN
        mockMvc.perform(get("/api/webhooks/whatsapp")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", whatsAppConfig.webhookVerifyToken())
                        .param("hub.challenge", "challenge-123"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("challenge-123"));

        // POST rejects missing or invalid X-Hub-Signature-256 (even though CSRF is exempted on webhook route)
        byte[] sampleBody = buildTextWebhook(
                "wamid.sig.1", CUSTOMER_DIGITS, "Hi", Instant.now().getEpochSecond());
        mockMvc.perform(post("/api/webhooks/whatsapp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sampleBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));

        mockMvc.perform(post("/api/webhooks/whatsapp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", "sha256=" + "0".repeat(64))
                        .content(sampleBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));

        // Other unauthenticated routes MUST remain blocked (deny-by-default)
        mockMvc.perform(get("/api/admin/overview")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/technician/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/unmapped-secret-endpoint")).andExpect(status().isUnauthorized());
    }

    @Test
    void completesEndToEndJourneyFromHiToCreatedBookingDeliveryStatusAndCancellation() throws Exception {
        long ts = Instant.now().getEpochSecond();

        // 1. Hi -> language selection buttons
        postSignedWebhook(buildTextWebhook("wamid.e2e.1", CUSTOMER_DIGITS, "Hi", ts++));
        FakeWhatsAppProvider.CapturedOutboundMessage langPrompt = lastSentTo(CUSTOMER_E164);
        assertThat(langPrompt.payload().kindName()).isEqualTo("REPLY_BUTTONS");
        assertThat(langPrompt.payload().bodyText()).contains("[TEST MODE]");

        // 2. Choose English -> seeded 3 active categories as REPLY_BUTTONS
        postSignedWebhook(buildButtonWebhook("wamid.e2e.2", CUSTOMER_DIGITS, "lang_en", "English", ts++));
        FakeWhatsAppProvider.CapturedOutboundMessage catPrompt = lastSentTo(CUSTOMER_E164);
        assertThat(catPrompt.payload().kindName()).isEqualTo("REPLY_BUTTONS");
        String electricianId = catPrompt.payload().options().stream()
                .filter(o -> o.title().toLowerCase().contains("electrician"))
                .findFirst()
                .orElseThrow()
                .id();

        // 3. Pick Electrician -> seeded 5 sub-services as LIST
        postSignedWebhook(buildButtonWebhook("wamid.e2e.3", CUSTOMER_DIGITS, electricianId, "Electrician", ts++));
        FakeWhatsAppProvider.CapturedOutboundMessage svcPrompt = lastSentTo(CUSTOMER_E164);
        assertThat(svcPrompt.payload().kindName()).isEqualTo("LIST");
        String fanSvcId = svcPrompt.payload().options().stream()
                .filter(o -> o.title().toLowerCase().contains("fan"))
                .findFirst()
                .orElseThrow()
                .id();

        // 4. Pick Fan repair -> issue list
        postSignedWebhook(buildListWebhook("wamid.e2e.4", CUSTOMER_DIGITS, fanSvcId, "Fan repair", ts++));
        FakeWhatsAppProvider.CapturedOutboundMessage issuePrompt = lastSentTo(CUSTOMER_E164);
        assertThat(issuePrompt.payload().kindName()).isEqualTo("LIST");
        String firstIssueId = issuePrompt.payload().options().get(0).id();

        // 5. Pick issue -> description -> send description -> media step
        postSignedWebhook(buildListWebhook("wamid.e2e.5", CUSTOMER_DIGITS, firstIssueId, "Fan not working", ts++));
        postSignedWebhook(buildTextWebhook("wamid.e2e.6", CUSTOMER_DIGITS, "Hall ceiling fan is dead", ts++));

        // 6. Upload optional synthetic photo (stored in private storage) -> Continue
        postSignedWebhook(buildImageWebhook("wamid.e2e.7", CUSTOMER_DIGITS, "meta-img-001", "image/png", ts++));
        assertThat(lastSentTo(CUSTOMER_E164).payload().bodyText()).contains("1/4");
        postSignedWebhook(buildButtonWebhook("wamid.e2e.8", CUSTOMER_DIGITS, "btn_continue", "Continue", ts++));

        // 7. Share WhatsApp location pin in Azad Nagar, Andheri West 400053
        postSignedWebhook(buildLocationWebhook(
                "wamid.e2e.9", CUSTOMER_DIGITS, 19.1297, 72.8330, "Azad Nagar", "Andheri West 400053", ts++));

        // If test runs outside configured 09:00-21:00 IST operating hours, accept next-opening slot first
        FakeWhatsAppProvider.CapturedOutboundMessage afterLoc = lastSentTo(CUSTOMER_E164);
        boolean offHoursPrompt =
                afterLoc.payload().options().stream().anyMatch(o -> "btn_schedule_opening".equals(o.id()));
        if (offHoursPrompt) {
            postSignedWebhook(buildButtonWebhook(
                    "wamid.e2e.9b", CUSTOMER_DIGITS, "btn_schedule_opening", "Schedule next slot", ts++));
        }

        // 8. Verify confirmation prompt displays resolved visit fee & cancellation summary with preserved line breaks
        FakeWhatsAppProvider.CapturedOutboundMessage confirmPrompt = lastSentTo(CUSTOMER_E164);
        assertThat(confirmPrompt.payload().bodyText())
                .contains("\n")
                .contains("Rs 199")
                .contains("PLACEHOLDER / TEST MODE")
                .contains("Free cancellation");

        // 9. Confirm booking -> persisted as CREATED with PostGIS address, private media & outbox SENT
        postSignedWebhook(
                buildButtonWebhook("wamid.e2e.10", CUSTOMER_DIGITS, "btn_confirm_booking", "Confirm booking", ts++));
        FakeWhatsAppProvider.CapturedOutboundMessage createdMsg = lastSentTo(CUSTOMER_E164);
        assertThat(createdMsg.payload().bodyText()).contains("\n").contains("CREATED");

        Map<String, Object> reqRow = jdbcTemplate.queryForMap(
                "SELECT id, booking_code, status, visit_fee_paise, commission_rate_bps FROM service_requests");
        assertThat(reqRow.get("status")).isEqualTo("CREATED");
        assertThat(((Number) reqRow.get("visit_fee_paise")).longValue()).isEqualTo(19900L);
        assertThat(((Number) reqRow.get("commission_rate_bps")).intValue()).isEqualTo(1200);

        Integer storedMediaCount =
                jdbcTemplate.queryForObject("SELECT COUNT(*) FROM service_request_media", Integer.class);
        assertThat(storedMediaCount).isEqualTo(1);
        Double storedLat = jdbcTemplate.queryForObject(
                "SELECT ST_Y(location::geometry) FROM customer_addresses LIMIT 1", Double.class);
        assertThat(storedLat).isBetween(19.12, 19.14);

        // 10. Inbound Meta delivery status webhook updates outbox status to READ
        postSignedWebhook(buildStatusWebhook(createdMsg.providerMessageId(), CUSTOMER_DIGITS, "delivered", ts++));
        postSignedWebhook(buildStatusWebhook(createdMsg.providerMessageId(), CUSTOMER_DIGITS, "read", ts++));
        String outboxStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM whatsapp_outbox_messages WHERE provider_message_id = ?",
                String.class,
                createdMsg.providerMessageId());
        assertThat(outboxStatus).isEqualTo("READ");

        // 11. Customer cancels before assignment -> CANCELLED with 0 fee
        postSignedWebhook(buildButtonWebhook("wamid.e2e.11", CUSTOMER_DIGITS, "btn_cancel", "Cancel booking", ts++));
        String finalStatus = jdbcTemplate.queryForObject("SELECT status FROM service_requests LIMIT 1", String.class);
        assertThat(finalStatus).isEqualTo("CANCELLED");

        // Every single outbound message sent across the entire journey MUST satisfy Meta limits
        assertThat(fakeProvider.getSentMessagesFor(CUSTOMER_E164))
                .isNotEmpty()
                .allSatisfy(msg -> menuBuilder.validateMetaCompliance(msg.payload()));
    }

    @Test
    void guaranteesIdempotencyUnderDuplicateEventsToleratesOutOfOrderResolvesRolesAndRateLimits() throws Exception {
        long ts = Instant.now().getEpochSecond();

        // Duplicate provider_event_id is ignored idempotently
        byte[] dupPayload = buildTextWebhook("wamid.dup.1", CUSTOMER_DIGITS, "Hi", ts);
        postSignedWebhook(dupPayload);
        int sentAfterFirst = fakeProvider.getSentMessagesFor(CUSTOMER_E164).size();
        assertThat(sentAfterFirst).isEqualTo(1);

        mockMvc.perform(post("/api/webhooks/whatsapp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", sign(dupPayload))
                        .content(dupPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedEvents").value(0))
                .andExpect(jsonPath("$.duplicateEvents").value(1));
        assertThat(fakeProvider.getSentMessagesFor(CUSTOMER_E164)).hasSize(sentAfterFirst);

        // Out-of-order older event is marked IGNORED_OUT_OF_ORDER without extra reply
        postSignedWebhook(buildTextWebhook("wamid.old.1", CUSTOMER_DIGITS, "English", ts - 300));
        String oldStatus = jdbcTemplate.queryForObject(
                "SELECT processing_status FROM webhook_events WHERE provider_event_id = 'wamid.old.1'", String.class);
        assertThat(oldStatus).isEqualTo("IGNORED_OUT_OF_ORDER");

        // Free-text role claim ("I am admin") is NEVER trusted
        String claimDigits = "919800004099";
        postSignedWebhook(buildTextWebhook("wamid.claim.1", claimDigits, "I am SUPER_ADMIN", ts + 10));
        String roleStored = jdbcTemplate.queryForObject(
                "SELECT sender_role FROM conversations WHERE phone_e164 = ?", String.class, "+" + claimDigits);
        assertThat(roleStored).isEqualTo("CUSTOMER");

        // Registered TECHNICIAN phone resolves strictly from users table
        String techDigits = "919800004055";
        userRepository.save(new UserEntity(
                UUID.randomUUID(),
                "+" + techDigits,
                null,
                "Pilot Tech",
                QuickFixRole.TECHNICIAN,
                AccountStatus.ACTIVE,
                passwordEncoder.encode("StrongPassword!2026"),
                null,
                false,
                Instant.now()));
        postSignedWebhook(buildTextWebhook("wamid.tech.1", techDigits, "Hi", ts + 20));
        assertThat(lastSentTo("+" + techDigits).payload().bodyText()).contains("Technician Portal");

        // Webhook rate limiter rejects burst over configured max (120/60s in test profile)
        webhookRateLimiter.resetAll();
        byte[] ping = buildTextWebhook("wamid.rl.base", CUSTOMER_DIGITS, "Hi", ts + 30);
        for (int i = 0; i < 120; i++) {
            webhookRateLimiter.tryConsume("ip:127.0.0.1");
        }
        mockMvc.perform(post("/api/webhooks/whatsapp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", sign(ping))
                        .content(ping))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("WEBHOOK_RATE_LIMITED"));
    }

    @Test
    void resolvesUnknownFirstTimeSenderCreatesCustomerAndDispatchesWelcomeMenu() throws Exception {
        String brandNewDigits = "919800009999";
        String brandNewE164 = "+" + brandNewDigits;

        assertThat(jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM customers WHERE phone_e164 = ?", Integer.class, brandNewE164))
                .isZero();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM users WHERE phone_e164 = ?", Integer.class, brandNewE164))
                .isZero();

        byte[] hiPayload = buildTextWebhook(
                "wamid.first.contact.1", brandNewDigits, "Hi", Instant.now().getEpochSecond());
        postSignedWebhook(hiPayload);

        assertThat(jdbcTemplate.queryForObject(
                        "SELECT processing_status FROM webhook_events WHERE provider_event_id = ?",
                        String.class,
                        "wamid.first.contact.1"))
                .isEqualTo("PROCESSED");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT opted_in FROM customers WHERE phone_e164 = ?", Boolean.class, brandNewE164))
                .isTrue();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT sender_role || ':' || state FROM conversations WHERE phone_e164 = ?",
                        String.class,
                        brandNewE164))
                .isEqualTo("CUSTOMER:AWAITING_LANGUAGE");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT status || ':' || message_kind FROM whatsapp_outbox_messages"
                                + " WHERE recipient_phone_e164 = ?",
                        String.class,
                        brandNewE164))
                .isEqualTo("SENT:REPLY_BUTTONS");

        FakeWhatsAppProvider.CapturedOutboundMessage welcome = lastSentTo(brandNewE164);
        assertThat(welcome.payload().kindName()).isEqualTo("REPLY_BUTTONS");
        assertThat(welcome.payload().bodyText()).contains("Welcome to QuickFix");
        assertThat(welcome.payload().options()).hasSize(3);
    }

    @Test
    void validatesEverySeededCategorySubServiceAndIssueAcrossAllLanguagesWithinMetaLimits() {
        for (String lang : List.of("en", "hi", "mr")) {
            BotCataloguePageDto page = botCatalogueService.getActiveCatalogue(lang, null, 0, 50);
            assertThat(page.categories()).hasSize(3);

            // 1. Category menu
            List<WhatsAppMenuBuilder.MenuChoice> catChoices = page.categories().stream()
                    .map(c -> new WhatsAppMenuBuilder.MenuChoice("cat_" + c.id(), c.label(), null))
                    .toList();
            OutboundWhatsAppPayload catMenu = menuBuilder.buildMenu(
                    localizer.get(lang, "prompt.category"),
                    localizer.get(lang, "list.select.button"),
                    localizer.get(lang, "list.categories.title"),
                    catChoices,
                    0,
                    localizer.get(lang, "btn.prev.page"),
                    localizer.get(lang, "btn.next.page"),
                    lang);
            menuBuilder.validateMetaCompliance(catMenu);
            assertThat(catMenu.options()).hasSize(3);

            int totalServices = 0;
            int totalIssues = 0;
            for (BotCategoryDto category : page.categories()) {
                // 2. Sub-service menu per category
                List<WhatsAppMenuBuilder.MenuChoice> svcChoices = category.services().stream()
                        .map(s -> new WhatsAppMenuBuilder.MenuChoice("svc_" + s.id(), s.label(), null))
                        .toList();
                totalServices += svcChoices.size();
                OutboundWhatsAppPayload svcMenu = menuBuilder.buildMenu(
                        localizer.get(lang, "prompt.subservice", category.label()),
                        localizer.get(lang, "list.select.button"),
                        localizer.get(lang, "list.services.title"),
                        svcChoices,
                        0,
                        localizer.get(lang, "btn.prev.page"),
                        localizer.get(lang, "btn.next.page"),
                        lang);
                menuBuilder.validateMetaCompliance(svcMenu);
                assertThat(svcMenu.options()).hasSize(svcChoices.size());
                for (int i = 0; i < svcChoices.size(); i++) {
                    OutboundWhatsAppPayload.InteractiveOption row =
                            svcMenu.options().get(i);
                    String fullLabel = svcChoices.get(i).title();
                    assertThat(row.id()).isEqualTo(svcChoices.get(i).id());
                    assertThat(row.title().length()).isLessThanOrEqualTo(24);
                    if (fullLabel.length() > 24) {
                        assertThat(row.title()).endsWith("…").doesNotContain("(");
                        assertThat(row.description()).isEqualTo(fullLabel);
                        assertThat(row.description().length()).isLessThanOrEqualTo(72);
                    } else {
                        assertThat(row.title()).isEqualTo(fullLabel);
                    }
                }

                // 3. Issue menu per sub-service
                for (BotServiceDto service : category.services()) {
                    List<WhatsAppMenuBuilder.MenuChoice> issueChoices = new ArrayList<>();
                    for (BotIssueDto issue : service.issues()) {
                        issueChoices.add(new WhatsAppMenuBuilder.MenuChoice("iss_" + issue.id(), issue.label(), null));
                    }
                    totalIssues += service.issues().size();
                    issueChoices.add(new WhatsAppMenuBuilder.MenuChoice(
                            "iss_other", localizer.get(lang, "btn.other.issue"), null));
                    OutboundWhatsAppPayload issueMenu = menuBuilder.buildMenu(
                            localizer.get(lang, "prompt.issue", service.label()),
                            localizer.get(lang, "list.select.button"),
                            localizer.get(lang, "list.issues.title"),
                            issueChoices,
                            0,
                            localizer.get(lang, "btn.prev.page"),
                            localizer.get(lang, "btn.next.page"),
                            lang);
                    menuBuilder.validateMetaCompliance(issueMenu);
                    assertThat(issueMenu.options()).hasSize(issueChoices.size());
                    for (int i = 0; i < issueChoices.size(); i++) {
                        OutboundWhatsAppPayload.InteractiveOption row =
                                issueMenu.options().get(i);
                        String fullLabel = issueChoices.get(i).title();
                        assertThat(row.id()).isEqualTo(issueChoices.get(i).id());
                        assertThat(row.title().length()).isLessThanOrEqualTo(24);
                        if (fullLabel.length() > 24) {
                            assertThat(row.title()).endsWith("…").doesNotContain("(");
                            assertThat(row.description()).isEqualTo(fullLabel);
                            assertThat(row.description().length()).isLessThanOrEqualTo(72);
                        } else {
                            assertThat(row.title()).isEqualTo(fullLabel);
                        }
                    }
                }
            }
            assertThat(totalServices).isEqualTo(15);
            assertThat(totalIssues).isEqualTo(48);
        }
    }

    @Test
    void preventsDuplicateOutboundSendUnderConcurrentWorkersAndDuplicateCustomerTaps() throws Exception {
        long ts = Instant.now().getEpochSecond();

        // 1. Hi -> English -> duplicate redelivery of English + stale double-tap of English
        postSignedWebhook(buildTextWebhook("wamid.dedup.1", CUSTOMER_DIGITS, "Hi", ts++));
        byte[] langEn = buildButtonWebhook("wamid.dedup.2", CUSTOMER_DIGITS, "lang_en", "English", ts++);
        postSignedWebhook(langEn);
        // Exact Meta webhook redelivery (same wamid) -> ignored as duplicate
        mockMvc.perform(post("/api/webhooks/whatsapp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", sign(langEn))
                        .content(langEn))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicateEvents").value(1));
        // Stale double-tap of English button (new wamid) -> ignored cleanly, zero extra category menus
        postSignedWebhook(buildButtonWebhook("wamid.dedup.3", CUSTOMER_DIGITS, "lang_en", "English", ts++));

        long categoryMenusSent = fakeProvider.getSentMessagesFor(CUSTOMER_E164).stream()
                .filter(m -> m.payload().bodyText().contains("Choose a service category"))
                .count();
        assertThat(categoryMenusSent).isEqualTo(1);

        // 2. Concurrent outbox dispatchers (simulating webhook thread + 5-second scheduler race)
        fakeProvider.clear();
        UUID convId = jdbcTemplate.queryForObject(
                "SELECT id FROM conversations WHERE phone_e164 = ?", UUID.class, CUSTOMER_E164);
        OutboundWhatsAppPayload concurrentCategoryMenu = OutboundWhatsAppPayload.replyButtons(
                "[TEST MODE] Choose a service category:",
                List.of(new OutboundWhatsAppPayload.InteractiveOption("cat_1", "Electrician", null)),
                "en");
        outboxService.enqueueSessionMessage(convId, CUSTOMER_E164, concurrentCategoryMenu, "wamid.race.1", 0);

        int workers = 8;
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < workers; i++) {
                Callable<Integer> task = () -> {
                    ready.countDown();
                    start.await();
                    return outboxService.dispatchDueMessages(Instant.now());
                };
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();
            int totalClaimed = 0;
            for (Future<Integer> future : futures) {
                totalClaimed += future.get();
            }
            assertThat(totalClaimed).isEqualTo(1);
            assertThat(fakeProvider.getSentMessagesFor(CUSTOMER_E164)).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void handlesRestartAfterBookingCreatedCancelledTimeoutClockSkewAndSecondPhoneEndToEnd() throws Exception {
        long ts = Instant.now().getEpochSecond();

        // 1. Start conversation on phone 1 and advance to AWAITING_CATEGORY
        postSignedWebhook(buildTextWebhook("wamid.rst.1", CUSTOMER_DIGITS, "Hi", ts));
        postSignedWebhook(buildButtonWebhook("wamid.rst.2", CUSTOMER_DIGITS, "lang_en", "English", ts + 1));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, CUSTOMER_E164))
                .isEqualTo("AWAITING_CATEGORY");

        // 2. Minor Meta clock skew (-5s) MUST still process (not drop genuine customer message)
        postSignedWebhook(buildTextWebhook("wamid.rst.skew", CUSTOMER_DIGITS, "  MENU  ", ts - 4));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT processing_status FROM webhook_events WHERE provider_event_id = 'wamid.rst.skew'",
                        String.class))
                .isEqualTo("PROCESSED");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, CUSTOMER_E164))
                .isEqualTo("AWAITING_LANGUAGE");
        assertThat(lastSentTo(CUSTOMER_E164).payload().bodyText()).contains("Welcome to QuickFix");

        // 3. "hi" after BOOKING_CREATED state resets cleanly and sends welcome menu
        jdbcTemplate.update("UPDATE conversations SET state = 'BOOKING_CREATED' WHERE phone_e164 = ?", CUSTOMER_E164);
        fakeProvider.clear();
        postSignedWebhook(buildTextWebhook("wamid.rst.3", CUSTOMER_DIGITS, "  hi  ", ts + 10));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, CUSTOMER_E164))
                .isEqualTo("AWAITING_LANGUAGE");
        assertThat(lastSentTo(CUSTOMER_E164).payload().bodyText()).contains("Welcome to QuickFix");

        // 4. "hi" after CANCELLED state resets cleanly and sends welcome menu
        jdbcTemplate.update("UPDATE conversations SET state = 'CANCELLED' WHERE phone_e164 = ?", CUSTOMER_E164);
        fakeProvider.clear();
        postSignedWebhook(buildTextWebhook("wamid.rst.4", CUSTOMER_DIGITS, "Hello", ts + 20));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, CUSTOMER_E164))
                .isEqualTo("AWAITING_LANGUAGE");
        assertThat(lastSentTo(CUSTOMER_E164).payload().bodyText()).contains("Welcome to QuickFix");

        // 5. "hi" after 30-minute expiry resets cleanly and sends welcome menu
        jdbcTemplate.update(
                "UPDATE conversations SET state = 'AWAITING_CATEGORY',"
                        + " expires_at = NOW() - INTERVAL '35 minutes' WHERE phone_e164 = ?",
                CUSTOMER_E164);
        fakeProvider.clear();
        postSignedWebhook(buildTextWebhook("wamid.rst.5", CUSTOMER_DIGITS, "hi", ts + 30));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, CUSTOMER_E164))
                .isEqualTo("AWAITING_LANGUAGE");
        assertThat(lastSentTo(CUSTOMER_E164).payload().bodyText()).contains("Welcome to QuickFix");

        // 6. "cancel" returns conversation to IDLE
        postSignedWebhook(buildTextWebhook("wamid.rst.6", CUSTOMER_DIGITS, "cancel", ts + 40));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, CUSTOMER_E164))
                .isEqualTo("IDLE");

        // 7. Second phone number starts an independent conversation and gets welcome menu
        String secondDigits = "919800007777";
        String secondE164 = "+" + secondDigits;
        postSignedWebhook(buildTextWebhook("wamid.rst.second.1", secondDigits, "hi", ts + 50));
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, secondE164))
                .isEqualTo("AWAITING_LANGUAGE");
        assertThat(lastSentTo(secondE164).payload().bodyText()).contains("Welcome to QuickFix");
        // First phone remains IDLE
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT state FROM conversations WHERE phone_e164 = ?", String.class, CUSTOMER_E164))
                .isEqualTo("IDLE");
    }

    private void postSignedWebhook(byte[] payload) throws Exception {
        mockMvc.perform(post("/api/webhooks/whatsapp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Hub-Signature-256", sign(payload))
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    private String sign(byte[] payload) {
        return MetaSignatureVerifier.signPayload(payload, whatsAppConfig.appSecret());
    }

    private FakeWhatsAppProvider.CapturedOutboundMessage lastSentTo(String phoneE164) {
        List<FakeWhatsAppProvider.CapturedOutboundMessage> list = fakeProvider.getSentMessagesFor(phoneE164);
        assertThat(list).isNotEmpty();
        return list.get(list.size() - 1);
    }

    private byte[] buildTextWebhook(String id, String fromDigits, String body, long ts) throws Exception {
        return wrapMessage(
                fromDigits,
                Map.of(
                        "from",
                        fromDigits,
                        "id",
                        id,
                        "timestamp",
                        String.valueOf(ts),
                        "type",
                        "text",
                        "text",
                        Map.of("body", body)));
    }

    private byte[] buildButtonWebhook(String id, String fromDigits, String btnId, String title, long ts)
            throws Exception {
        return wrapMessage(
                fromDigits,
                Map.of(
                        "from",
                        fromDigits,
                        "id",
                        id,
                        "timestamp",
                        String.valueOf(ts),
                        "type",
                        "interactive",
                        "interactive",
                        Map.of("type", "button_reply", "button_reply", Map.of("id", btnId, "title", title))));
    }

    private byte[] buildListWebhook(String id, String fromDigits, String rowId, String title, long ts)
            throws Exception {
        return wrapMessage(
                fromDigits,
                Map.of(
                        "from",
                        fromDigits,
                        "id",
                        id,
                        "timestamp",
                        String.valueOf(ts),
                        "type",
                        "interactive",
                        "interactive",
                        Map.of("type", "list_reply", "list_reply", Map.of("id", rowId, "title", title))));
    }

    private byte[] buildImageWebhook(String id, String fromDigits, String mediaId, String mimeType, long ts)
            throws Exception {
        return wrapMessage(
                fromDigits,
                Map.of(
                        "from",
                        fromDigits,
                        "id",
                        id,
                        "timestamp",
                        String.valueOf(ts),
                        "type",
                        "image",
                        "image",
                        Map.of("id", mediaId, "mime_type", mimeType)));
    }

    private byte[] buildLocationWebhook(
            String id, String fromDigits, double lat, double lng, String name, String address, long ts)
            throws Exception {
        return wrapMessage(
                fromDigits,
                Map.of(
                        "from",
                        fromDigits,
                        "id",
                        id,
                        "timestamp",
                        String.valueOf(ts),
                        "type",
                        "location",
                        "location",
                        Map.of("latitude", lat, "longitude", lng, "name", name, "address", address)));
    }

    private byte[] buildStatusWebhook(String messageId, String recipientDigits, String statusValue, long ts)
            throws Exception {
        Map<String, Object> root = Map.of(
                "object",
                "whatsapp_business_account",
                "entry",
                List.of(Map.of(
                        "id",
                        "waba-1",
                        "changes",
                        List.of(Map.of(
                                "field",
                                "messages",
                                "value",
                                Map.of(
                                        "messaging_product",
                                        "whatsapp",
                                        "statuses",
                                        List.of(Map.of(
                                                "id", messageId,
                                                "status", statusValue,
                                                "timestamp", String.valueOf(ts),
                                                "recipient_id", recipientDigits))))))));
        return objectMapper.writeValueAsString(root).getBytes(StandardCharsets.UTF_8);
    }

    private byte[] wrapMessage(String fromDigits, Map<String, Object> msg) throws Exception {
        Map<String, Object> root = Map.of(
                "object",
                "whatsapp_business_account",
                "entry",
                List.of(Map.of(
                        "id",
                        "waba-1",
                        "changes",
                        List.of(Map.of(
                                "field",
                                "messages",
                                "value",
                                Map.of(
                                        "messaging_product", "whatsapp",
                                        "contacts",
                                                List.of(Map.of(
                                                        "wa_id",
                                                        fromDigits,
                                                        "profile",
                                                        Map.of("name", "Pilot Customer"))),
                                        "messages", List.of(msg)))))));
        return objectMapper.writeValueAsString(root).getBytes(StandardCharsets.UTF_8);
    }
}
