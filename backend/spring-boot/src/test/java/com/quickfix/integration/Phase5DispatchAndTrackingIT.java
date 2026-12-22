package com.quickfix.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.booking.api.BookingCaptureService;
import com.quickfix.booking.api.BookingDispatchPort;
import com.quickfix.booking.api.BookingDispatchView;
import com.quickfix.booking.api.BookingLocationSource;
import com.quickfix.booking.api.BookingRequestDto;
import com.quickfix.booking.api.BookingStatus;
import com.quickfix.booking.api.CreateBookingRequestCommand;
import com.quickfix.catalogue.api.AreaOptionDto;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.catalogue.api.ServiceOptionDto;
import com.quickfix.dispatch.application.DispatchEngineService;
import com.quickfix.dispatch.domain.TechnicianOfferEntity;
import com.quickfix.dispatch.domain.TechnicianOfferStatus;
import com.quickfix.dispatch.repository.DispatchRoundRepository;
import com.quickfix.dispatch.repository.TechnicianOfferRepository;
import com.quickfix.dispatch.web.dto.ManualAssignRequest;
import com.quickfix.dispatch.web.dto.TechnicianJobCancelRequest;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.identity.api.TechnicianIdentityDto;
import com.quickfix.identity.api.WhatsAppSenderLookupService;
import com.quickfix.identity.application.TotpService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.presence.api.PresenceStateService;
import com.quickfix.presence.application.PresenceService;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.QuickFixRole;
import com.quickfix.technician.api.TechnicianDispatchLookupService;
import com.quickfix.tracking.api.CustomerTrackingService;
import com.quickfix.tracking.api.IssuedTrackingTokenDto;
import com.quickfix.whatsapp.application.FakeWhatsAppProvider;
import com.quickfix.whatsapp.application.WhatsAppOutboxService;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
class Phase5DispatchAndTrackingIT extends PostgresPostgisTestBase {

    private static final Logger LOGGER = LoggerFactory.getLogger(Phase5DispatchAndTrackingIT.class);
    private static final double AZAD_NAGAR_LAT = 19.1330;
    private static final double AZAD_NAGAR_LNG = 72.8295;
    private static final String TEST_PASSWORD = "StrongPassword!2026";

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final IdentityAdminSummaryService identitySummaryService;
    private final WhatsAppSenderLookupService senderLookupService;
    private final CatalogueLookupService catalogueLookupService;
    private final TechnicianDispatchLookupService technicianLookupService;
    private final PresenceStateService presenceStateService;
    private final PresenceService presenceService;
    private final BookingCaptureService bookingCaptureService;
    private final BookingDispatchPort bookingDispatchPort;
    private final DispatchEngineService dispatchEngineService;
    private final DispatchRoundRepository roundRepository;
    private final TechnicianOfferRepository offerRepository;
    private final CustomerTrackingService customerTrackingService;
    private final FakeWhatsAppProvider fakeProvider;
    private final WhatsAppOutboxService outboxService;

    private UUID fanServiceId;
    private UUID azadNagarAreaId;

    @Autowired
    @SuppressWarnings("checkstyle:ParameterNumber")
    Phase5DispatchAndTrackingIT(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            IdentityAdminSummaryService identitySummaryService,
            WhatsAppSenderLookupService senderLookupService,
            CatalogueLookupService catalogueLookupService,
            TechnicianDispatchLookupService technicianLookupService,
            PresenceStateService presenceStateService,
            PresenceService presenceService,
            BookingCaptureService bookingCaptureService,
            BookingDispatchPort bookingDispatchPort,
            DispatchEngineService dispatchEngineService,
            DispatchRoundRepository roundRepository,
            TechnicianOfferRepository offerRepository,
            CustomerTrackingService customerTrackingService,
            FakeWhatsAppProvider fakeProvider,
            WhatsAppOutboxService outboxService) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.identitySummaryService = identitySummaryService;
        this.senderLookupService = senderLookupService;
        this.catalogueLookupService = catalogueLookupService;
        this.technicianLookupService = technicianLookupService;
        this.presenceStateService = presenceStateService;
        this.presenceService = presenceService;
        this.bookingCaptureService = bookingCaptureService;
        this.bookingDispatchPort = bookingDispatchPort;
        this.dispatchEngineService = dispatchEngineService;
        this.roundRepository = roundRepository;
        this.offerRepository = offerRepository;
        this.customerTrackingService = customerTrackingService;
        this.fakeProvider = fakeProvider;
        this.outboxService = outboxService;
    }

    @BeforeEach
    void setUp() {
        cleanPhase5State();
        ensureOpenOperatingHoursForTests();
        fanServiceId = catalogueLookupService.listActiveServices().stream()
                .filter(s -> "elec-fan".equals(s.slug()))
                .map(ServiceOptionDto::serviceId)
                .findFirst()
                .orElseThrow();
        azadNagarAreaId = catalogueLookupService.listActiveAreas().stream()
                .map(AreaOptionDto::areaId)
                .findFirst()
                .orElseThrow();
    }

    @AfterEach
    void tearDown() {
        cleanPhase5State();
        restoreDefaultOperatingHours();
    }

    private void cleanPhase5State() {
        fakeProvider.clear();
        jdbcTemplate.execute("DELETE FROM customer_tracking_tokens");
        jdbcTemplate.execute("DELETE FROM technician_offers");
        jdbcTemplate.execute("DELETE FROM dispatch_rounds");
        jdbcTemplate.execute("DELETE FROM technician_cancellations");
        jdbcTemplate.execute("DELETE FROM whatsapp_outbox_messages");
        jdbcTemplate.execute("DELETE FROM webhook_events");
        jdbcTemplate.execute("DELETE FROM conversations");
        jdbcTemplate.execute("DELETE FROM service_request_media");
        jdbcTemplate.execute("DELETE FROM service_requests");
        jdbcTemplate.execute("DELETE FROM customer_addresses");
        jdbcTemplate.execute("DELETE FROM customers");
        jdbcTemplate.execute("DELETE FROM technician_location_snapshots");
        jdbcTemplate.execute("DELETE FROM technician_presence");
        jdbcTemplate.execute("DELETE FROM technician_terms_acceptances");
        jdbcTemplate.execute("DELETE FROM technician_service_areas");
        jdbcTemplate.execute("DELETE FROM technician_skills");
        jdbcTemplate.execute("DELETE FROM technician_documents");
        jdbcTemplate.execute("DELETE FROM technician_support_tickets");
        jdbcTemplate.execute("DELETE FROM technicians");
        jdbcTemplate.execute("DELETE FROM technician_credentials");
        jdbcTemplate.execute("DELETE FROM auth_sessions");
        jdbcTemplate.execute("DELETE FROM audit_logs");
        userRepository.deleteAll();
    }

    @Test
    void concurrentAcceptanceAcrossSixTechniciansGuaranteesExactlyOneWinnerAndSingleTrackingLink() throws Exception {
        // Set batch_size = 6 so all 6 wave-1 technicians receive offers simultaneously
        jdbcTemplate.update("UPDATE dispatch_policy_configs SET batch_size = 6");

        List<UUID> techIds = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            techIds.add(createOnlineApprovedTech(
                    "+91900005100" + i, "RaceTech " + i, AZAD_NAGAR_LAT + (i * 0.0005), AZAD_NAGAR_LNG + (i * 0.0004)));
        }

        UUID customerId = createCustomer("+919800051099", "Priya Customer");
        BookingRequestDto booking = createBooking(customerId, AZAD_NAGAR_LAT, AZAD_NAGAR_LNG, null);
        dispatchEngineService.triggerDispatchIfEligible(booking.id());

        List<TechnicianOfferEntity> offers =
                offerRepository.findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(booking.id());
        assertThat(offers).hasSize(6);

        // All 6 technicians attempt to accept at the exact same instant
        CountDownLatch ready = new CountDownLatch(6);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(6);
        AtomicInteger winners = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        try {
            List<Future<Void>> futures = new ArrayList<>();
            for (TechnicianOfferEntity offer : offers) {
                Callable<Void> task = () -> {
                    ready.countDown();
                    start.await();
                    try {
                        dispatchEngineService.acceptOffer(offer.getId(), offer.getTechnicianId(), "PORTAL");
                        winners.incrementAndGet();
                    } catch (ApiException ex) {
                        if ("OFFER_ALREADY_TAKEN".equals(ex.getCode()) || "OFFER_NOT_PENDING".equals(ex.getCode())) {
                            conflicts.incrementAndGet();
                        } else {
                            throw ex;
                        }
                    }
                    return null;
                };
                futures.add(pool.submit(task));
            }
            ready.await();
            start.countDown();
            for (Future<Void> f : futures) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(winners.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(5);

        BookingDispatchView finalBooking =
                bookingDispatchPort.findRequestView(booking.id()).orElseThrow();
        assertThat(finalBooking.status()).isEqualTo(BookingStatus.ASSIGNED);
        assertThat(finalBooking.assignedTechnicianId()).isIn(techIds);

        List<TechnicianOfferEntity> finalOffers =
                offerRepository.findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(booking.id());
        assertThat(finalOffers.stream().filter(o -> o.getStatus() == TechnicianOfferStatus.ACCEPTED))
                .hasSize(1);
        assertThat(finalOffers.stream().filter(o -> o.getStatus() == TechnicianOfferStatus.LOST))
                .hasSize(5);

        // Exactly one winner is BUSY; all other 5 remain AVAILABLE
        long busyCount = techIds.stream()
                .map(id -> presenceStateService.getTechnicianLiveSnapshot(id).orElseThrow())
                .filter(p -> "BUSY".equals(p.status().name()))
                .count();
        assertThat(busyCount).isEqualTo(1);

        // Tracking link was queued to customer through outbox
        outboxService.dispatchDueMessages(Instant.now());
        assertThat(fakeProvider.getSentMessagesFor("+919800051099"))
                .anySatisfy(m -> assertThat(m.payload().bodyText()).contains("/track/"));
    }

    @Test
    void waveExpirySurvivesRestartAdvancesWavesReachesNoTechnicianAndSupportsCustomerRetry() {
        // Tech 1 in Wave 1 (0-1 km ~0.3 km), Tech 2 in Wave 2 (1-2 km ~1.5 km)
        UUID wave1Tech = createOnlineApprovedTech("+919000052001", "Wave1 Tech", 19.1355, 72.8300);
        UUID wave2Tech = createOnlineApprovedTech("+919000052002", "Wave2 Tech", 19.1460, 72.8330);

        UUID customerId = createCustomer("+919800052099", "Asha Customer");
        BookingRequestDto booking = createBooking(customerId, AZAD_NAGAR_LAT, AZAD_NAGAR_LNG, null);
        assertThat(dispatchEngineService.triggerDispatchIfEligible(booking.id()))
                .isTrue();

        // Wave 1 persisted in DB -> simulate server restart by expiring deadline directly in PostgreSQL
        List<TechnicianOfferEntity> wave1Offers =
                offerRepository.findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(booking.id());
        assertThat(wave1Offers).hasSize(1);
        assertThat(wave1Offers.getFirst().getTechnicianId()).isEqualTo(wave1Tech);
        assertThat(wave1Offers.getFirst().getWaveNumber()).isEqualTo(1);

        jdbcTemplate.update(
                "UPDATE dispatch_rounds SET expires_at = NOW() - INTERVAL '5 seconds' WHERE service_request_id = ?",
                booking.id());
        jdbcTemplate.update(
                "UPDATE technician_offers SET expires_at = NOW() - INTERVAL '5 seconds' WHERE service_request_id = ?",
                booking.id());

        // Worker sweep recovers persisted expired round and advances to Wave 2 (never re-notifying Wave 1 tech)
        DispatchEngineService.WorkerSweepResult sweep1 = dispatchEngineService.processDueDispatchWork();
        assertThat(sweep1.wavesExpired()).isEqualTo(1);

        List<TechnicianOfferEntity> afterWave2 =
                offerRepository.findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(booking.id());
        assertThat(afterWave2).hasSize(2);
        assertThat(afterWave2.get(0).getStatus()).isEqualTo(TechnicianOfferStatus.EXPIRED);
        assertThat(afterWave2.get(1).getTechnicianId()).isEqualTo(wave2Tech);
        assertThat(afterWave2.get(1).getStatus()).isEqualTo(TechnicianOfferStatus.PENDING);

        // Expire Wave 2 -> Waves 3 & max-radius have 0 new candidates -> NO_TECHNICIAN (no infinite loop!)
        jdbcTemplate.update(
                "UPDATE dispatch_rounds SET expires_at = NOW() - INTERVAL '5 seconds' WHERE status = 'ACTIVE'");
        jdbcTemplate.update(
                "UPDATE technician_offers SET expires_at = NOW() - INTERVAL '5 seconds' WHERE status = 'PENDING'");
        dispatchEngineService.processDueDispatchWork();

        BookingDispatchView noTechView =
                bookingDispatchPort.findRequestView(booking.id()).orElseThrow();
        assertThat(noTechView.status()).isEqualTo(BookingStatus.NO_TECHNICIAN);
        assertThat(dispatchEngineService.listNoTechnicianAlertsForAdmin())
                .extracting(a -> a.requestId())
                .contains(booking.id());

        // Subsequent worker tick must NOT auto-loop NO_TECHNICIAN
        DispatchEngineService.WorkerSweepResult idleSweep = dispatchEngineService.processDueDispatchWork();
        assertThat(idleSweep.dispatchesStarted()).isZero();
        assertThat(idleSweep.wavesExpired()).isZero();

        // Add a fresh Wave 1 tech, then customer replies "retry" -> dispatch restarts and offers new tech
        UUID retryTech = createOnlineApprovedTech("+919000052003", "Retry Tech", 19.1335, 72.8299);
        assertThat(dispatchEngineService.retryCustomerNoTechnicianBooking(customerId))
                .isPresent();
        BookingDispatchView retried =
                bookingDispatchPort.findRequestView(booking.id()).orElseThrow();
        assertThat(retried.status()).isEqualTo(BookingStatus.OFFERED);
        assertThat(offerRepository.findByServiceRequestIdAndStatus(booking.id(), TechnicianOfferStatus.PENDING))
                .extracting(TechnicianOfferEntity::getTechnicianId)
                .containsExactly(retryTech);
    }

    @Test
    void respectsOperatingHoursGateAndNeverDispatchesCancelledBooking() {
        createOnlineApprovedTech("+919000053001", "Gate Tech", 19.1335, 72.8298);
        UUID customerId = createCustomer("+919800053099", "Gate Customer");

        // Configure operating window guaranteed NOT to contain current IST time
        ZonedDateTime istNow = Instant.now().atZone(ZoneId.of("Asia/Kolkata"));
        LocalTime start = istNow.toLocalTime().plusHours(2).withSecond(0).withNano(0);
        LocalTime end = start.plusHours(1);
        if (!end.isAfter(start)) {
            start = LocalTime.of(2, 0);
            end = LocalTime.of(3, 0);
        }
        jdbcTemplate.update(
                "UPDATE dispatch_policy_configs SET operating_start_local = ?, operating_end_local = ?", start, end);

        BookingRequestDto offHoursBooking = createBooking(customerId, AZAD_NAGAR_LAT, AZAD_NAGAR_LNG, null);
        assertThat(dispatchEngineService.triggerDispatchIfEligible(offHoursBooking.id()))
                .isFalse();
        assertThat(bookingDispatchPort
                        .findRequestView(offHoursBooking.id())
                        .orElseThrow()
                        .status())
                .isEqualTo(BookingStatus.CREATED);

        // Open operating hours, cancel booking before dispatch -> MUST NEVER dispatch
        ensureOpenOperatingHoursForTests();
        bookingCaptureService.cancelBeforeAssignment(offHoursBooking.id(), customerId, "Changed mind");
        assertThat(dispatchEngineService.triggerDispatchIfEligible(offHoursBooking.id()))
                .isFalse();
        assertThat(offerRepository.findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(offHoursBooking.id()))
                .isEmpty();
    }

    @Test
    void reassignmentExcludesDeclinedAndCancelledTechsTracksThreeCancellationsAndEnforcesManualAssignRbac()
            throws Exception {
        UUID techA = createOnlineApprovedTech("+919000054001", "Tech Alpha", 19.1332, 72.8296);
        UUID techB = createOnlineApprovedTech("+919000054002", "Tech Beta", 19.1342, 72.8301);
        UUID techC = createOnlineApprovedTech("+919000054003", "Tech Gamma", 19.1352, 72.8306);

        // Batch size 1 so offers go one-by-one deterministically
        jdbcTemplate.update("UPDATE dispatch_policy_configs SET batch_size = 1");

        UUID customerId = createCustomer("+919800054099", "Reassign Customer");
        BookingRequestDto booking = createBooking(customerId, AZAD_NAGAR_LAT, AZAD_NAGAR_LNG, null);
        dispatchEngineService.triggerDispatchIfEligible(booking.id());

        // 1. Tech A declines -> Wave advances and Tech A is NEVER offered this booking again
        TechnicianOfferEntity offerA = offerRepository
                .findByServiceRequestIdAndStatus(booking.id(), TechnicianOfferStatus.PENDING)
                .getFirst();
        assertThat(offerA.getTechnicianId()).isEqualTo(techA);
        dispatchEngineService.declineOffer(offerA.getId(), techA, "Too busy", "PORTAL");

        // 2. Next offer goes to Tech B -> Tech B accepts, then cancels -> REASSIGNING + reliability tracked
        List<TechnicianOfferEntity> nextPending =
                offerRepository.findByServiceRequestIdAndStatus(booking.id(), TechnicianOfferStatus.PENDING);
        if (nextPending.isEmpty()) {
            // If wave 1 exhausted, force trigger or check remaining
            assertThat(bookingDispatchPort
                            .findRequestView(booking.id())
                            .orElseThrow()
                            .status())
                    .isIn(BookingStatus.OFFERED, BookingStatus.NO_TECHNICIAN);
        } else {
            TechnicianOfferEntity offerB = nextPending.getFirst();
            assertThat(offerB.getTechnicianId()).isNotEqualTo(techA);
            dispatchEngineService.acceptOffer(offerB.getId(), offerB.getTechnicianId(), "PORTAL");

            // Tech B cancels via REST endpoint
            Cookie[] techBCookies = loginTechnician("+919000054002");
            CsrfPair techCsrf = fetchCsrf("/api/technician/auth/csrf");
            mockMvc.perform(post("/api/jobs/" + booking.id() + "/cancel")
                            .cookie(withCsrf(techBCookies, techCsrf))
                            .header("X-XSRF-TOKEN", techCsrf.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new TechnicianJobCancelRequest("Vehicle breakdown on road"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cancellationsInLast7Days").value(1))
                    .andExpect(jsonPath("$.adminReviewOpened").value(false));

            // Neither Tech A (declined) nor Tech B (cancelled) receives a new offer on this booking
            List<UUID> pendingIds =
                    offerRepository
                            .findByServiceRequestIdAndStatus(booking.id(), TechnicianOfferStatus.PENDING)
                            .stream()
                            .map(TechnicianOfferEntity::getTechnicianId)
                            .toList();
            assertThat(pendingIds).doesNotContain(techA, techB);
        }

        // Verify 3 cancellations in 7 days opens an admin reliability review
        technicianLookupService.recordPostAcceptanceCancellation(techB, booking.id(), "Second cancel", Instant.now());
        var third = technicianLookupService.recordPostAcceptanceCancellation(
                techB, booking.id(), "Third cancel in 7 days", Instant.now());
        assertThat(third.cancellationsInLast7Days()).isGreaterThanOrEqualTo(3);
        assertThat(third.adminReviewOpened()).isTrue();
        Boolean reviewFlag = jdbcTemplate.queryForObject(
                "SELECT reliability_review_required FROM technicians WHERE user_id = ?", Boolean.class, techB);
        assertThat(reviewFlag).isTrue();

        // 3. Manual admin assignment: FINANCE_ADMIN is rejected with 403; OPERATIONS_ADMIN succeeds + audit log
        AdminSeed opsAdmin = createAdmin("ops-p5@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        AdminSeed finAdmin = createAdmin("fin-p5@quickfix.test", QuickFixRole.FINANCE_ADMIN);
        CsrfPair adminCsrf = fetchCsrf("/api/admin/auth/csrf");
        Cookie[] finCookies = loginAdmin(finAdmin);
        Cookie[] opsCookies = loginAdmin(opsAdmin);

        ManualAssignRequest assignReq = new ManualAssignRequest(techC, "Manual pilot assignment after reassignment");
        mockMvc.perform(post("/api/admin/requests/" + booking.id() + "/assign")
                        .cookie(withCsrf(finCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/requests/" + booking.id() + "/assign")
                        .cookie(withCsrf(opsCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.assignedTechnicianId").value(techC.toString()));

        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'ADMIN_MANUAL_ASSIGNMENT'", Integer.class);
        assertThat(auditCount).isGreaterThanOrEqualTo(1);
    }

    @Test
    void enforcesTrackingTokenSecurityHonestStaleStatesAdminLiveMapAuditAndLocalDevTools() throws Exception {
        AdminSeed opsAdmin = createAdmin("ops-map@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        AdminSeed finAdmin = createAdmin("fin-map@quickfix.test", QuickFixRole.FINANCE_ADMIN);
        CsrfPair adminCsrf = fetchCsrf("/api/admin/auth/csrf");
        Cookie[] opsCookies = loginAdmin(opsAdmin);
        Cookie[] finCookies = loginAdmin(finAdmin);

        // 1. Local/test-only seed endpoint creates 6 approved online pilot technicians around Azad Nagar
        MvcResult seedRes = mockMvc.perform(post("/api/admin/dev/seed-pilot-technicians")
                        .cookie(withCsrf(opsCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode seeded = objectMapper.readTree(seedRes.getResponse().getContentAsString());
        assertThat(seeded.size()).isEqualTo(6);
        UUID assignedTech = UUID.fromString(seeded.get(0).get("technicianId").asText());

        // 2. Create two bookings A & B; manually assign Tech 0 to Booking A
        UUID customerId = createCustomer("+919800055099", "Track Customer");
        BookingRequestDto bookingA = createBooking(customerId, AZAD_NAGAR_LAT, AZAD_NAGAR_LNG, null);
        BookingRequestDto bookingB = createBooking(customerId, AZAD_NAGAR_LAT, AZAD_NAGAR_LNG, null);

        mockMvc.perform(post("/api/admin/requests/" + bookingA.id() + "/assign")
                        .cookie(withCsrf(opsCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ManualAssignRequest(assignedTech, "Assign for live tracking test"))))
                .andExpect(status().isOk());

        // Issue fresh token for Booking A and verify LIVE EN_ROUTE response + Hindi NEEDS_REVIEW wording
        dispatchEngineService.updateTechnicianJobStatus(
                bookingA.id(), assignedTech, BookingStatus.EN_ROUTE, "127.0.0.1");
        IssuedTrackingTokenDto tokenA = customerTrackingService.issueTokenForBooking(bookingA.id(), Instant.now());

        mockMvc.perform(get("/api/public/track/" + tokenA.rawToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(bookingA.id().toString()))
                .andExpect(jsonPath("$.technicianFirstName").value("Aarav"))
                .andExpect(jsonPath("$.locationStatus").value("LIVE"))
                .andExpect(jsonPath("$.statusMessage").value("Your technician is on the way. Live location."))
                .andExpect(jsonPath("$.etaReliable").value(true))
                .andExpect(jsonPath("$.estimatedMinutesMin").isNumber())
                .andExpect(jsonPath("$.estimatedMinutesMax").isNumber());

        mockMvc.perform(get("/api/public/track/" + tokenA.rawToken()).param("lang", "hi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("hi"))
                .andExpect(jsonPath("$.translationNeedsReview").value(true));

        // 3. Cross-booking access with Token A against Booking B MUST be denied (403)
        assertThatThrownBy(() -> customerTrackingService.verifyTokenForBooking(tokenA.rawToken(), bookingB.id()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("different booking");

        // 4. Mark technician location STALE (> 45s old) -> honest STALE wording and etaReliable=false
        jdbcTemplate.update(
                "UPDATE technician_presence SET latest_location_at = NOW() - INTERVAL '3 minutes'"
                        + " WHERE technician_id = ?",
                assignedTech);
        presenceService.runMaintenanceSweep();

        mockMvc.perform(get("/api/public/track/" + tokenA.rawToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationStatus").value("STALE"))
                .andExpect(jsonPath("$.statusMessage")
                        .value(org.hamcrest.Matchers.containsString("Location not live. Last updated")))
                .andExpect(jsonPath("$.etaReliable").value(false))
                .andExpect(jsonPath("$.estimatedMinutesMin").doesNotExist());

        // 5. Expired token is denied (401) while satisfying chk_tracking_token_expiry (expires_at > issued_at)
        jdbcTemplate.update(
                "UPDATE customer_tracking_tokens "
                        + "SET issued_at = NOW() - INTERVAL '5 hours', expires_at = NOW() - INTERVAL '1 minute' "
                        + "WHERE id = ?",
                tokenA.tokenId());
        mockMvc.perform(get("/api/public/track/" + tokenA.rawToken())).andExpect(status().isUnauthorized());

        // 6. Fresh token revoked automatically when booking is cancelled (410 GONE)
        IssuedTrackingTokenDto tokenA2 = customerTrackingService.issueTokenForBooking(bookingA.id(), Instant.now());
        bookingCaptureService.cancelBeforeAssignment(bookingA.id(), customerId, "Customer cancelled");
        mockMvc.perform(get("/api/public/track/" + tokenA2.rawToken())).andExpect(status().isGone());

        // 7. Admin live map RBAC + audit log + masked dev outbox viewer
        mockMvc.perform(get("/api/admin/live-map").cookie(finCookies)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/live-map").cookie(opsCookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onlineCount").isNumber())
                .andExpect(jsonPath("$.technicians").isArray());

        Integer mapAuditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'ADMIN_LIVE_MAP_VIEWED'", Integer.class);
        assertThat(mapAuditCount).isGreaterThanOrEqualTo(1);

        MvcResult outboxRes = mockMvc.perform(get("/api/admin/dev/outbox").cookie(opsCookies))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(outboxRes.getResponse().getContentAsString())
                .contains("***99")
                .doesNotContain("+919800055099");
    }

    @Test
    void postGisNearbyMatchingQueryRunsWellUnder500msAtPilotScale() {
        // Seed 50 online technicians around Azad Nagar (pilot scale)
        for (int i = 0; i < 50; i++) {
            double latOffset = ((i % 10) - 5) * 0.004;
            double lngOffset = ((i / 10) - 2) * 0.004;
            createOnlineApprovedTech(
                    String.format("+91900006%04d", i),
                    "PerfTech " + i,
                    AZAD_NAGAR_LAT + latOffset,
                    AZAD_NAGAR_LNG + lngOffset);
        }
        jdbcTemplate.execute("ANALYZE technician_presence");

        Instant now = Instant.now();
        Instant freshAfter = now.minusSeconds(45);

        long startNs = System.nanoTime();
        var matches = presenceStateService.findFreshPostGisCandidates(
                AZAD_NAGAR_LAT, AZAD_NAGAR_LNG, 0.0, 3000.0, freshAfter, now);
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;

        List<String> explainLines = jdbcTemplate.queryForList(
                "EXPLAIN (ANALYZE, FORMAT TEXT) "
                        + "SELECT tp.technician_id, ST_Distance(tp.latest_location, "
                        + "  ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS distance_m "
                        + "FROM technician_presence tp "
                        + "WHERE tp.is_online = TRUE AND tp.status = 'AVAILABLE' "
                        + "  AND tp.location_sharing_enabled = TRUE "
                        + "  AND tp.location_state IN ('LIVE', 'DEGRADED') "
                        + "  AND tp.online_until > NOW() "
                        + "  AND tp.latest_location IS NOT NULL "
                        + "  AND tp.latest_location_at >= NOW() - INTERVAL '45 seconds' "
                        + "  AND ST_DWithin(tp.latest_location, "
                        + "      ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, 3000.0) "
                        + "ORDER BY distance_m ASC",
                String.class,
                AZAD_NAGAR_LNG,
                AZAD_NAGAR_LAT,
                AZAD_NAGAR_LNG,
                AZAD_NAGAR_LAT);

        LOGGER.info(
                "PostGIS pilot-scale matching ({} hits, {} ms):\n{}",
                matches.size(),
                elapsedMs,
                String.join("\n", explainLines));
        assertThat(matches).isNotEmpty();
        assertThat(elapsedMs).isLessThan(500L);
        assertThat(String.join("\n", explainLines)).contains("Execution Time:");
    }

    private UUID createOnlineApprovedTech(String phone, String name, double lat, double lng) {
        TechnicianIdentityDto identity = identitySummaryService.createTechnicianAccount(phone, name, TEST_PASSWORD);
        Instant now = Instant.now();
        technicianLookupService.provisionApprovedPilotTechnician(
                identity.userId(),
                List.of(fanServiceId),
                azadNagarAreaId,
                "en",
                "v1.0-PLACEHOLDER-TEST-MODE",
                lat,
                lng,
                now);
        presenceStateService.goOnlineForLocalSeed(identity.userId(), lat, lng, 12.0f, now);
        return identity.userId();
    }

    private UUID createCustomer(String phoneE164, String displayName) {
        return senderLookupService
                .resolveOrRegisterSender(phoneE164, displayName)
                .customerId();
    }

    private BookingRequestDto createBooking(UUID customerId, double lat, double lng, Instant scheduledFor) {
        return bookingCaptureService.createServiceRequest(new CreateBookingRequestCommand(
                customerId,
                null,
                fanServiceId,
                null,
                "Ceiling fan not working",
                "en",
                BookingLocationSource.WHATSAPP_PIN,
                "Flat 402, Azad Nagar, Andheri West, Mumbai 400053",
                "Near Azad Nagar Metro",
                "400053",
                lat,
                lng,
                azadNagarAreaId,
                scheduledFor,
                false,
                List.of()));
    }

    private void ensureOpenOperatingHoursForTests() {
        jdbcTemplate.update("UPDATE dispatch_policy_configs SET operating_start_local = '00:00:00',"
                + " operating_end_local = '23:59:59', batch_size = 3");
    }

    private void restoreDefaultOperatingHours() {
        jdbcTemplate.update("UPDATE dispatch_policy_configs SET operating_start_local = '09:00:00',"
                + " operating_end_local = '21:00:00', batch_size = 3");
    }

    private AdminSeed createAdmin(String email, QuickFixRole role) {
        String totpSecret = totpService.generateBase32Secret();
        UUID id = UUID.randomUUID();
        userRepository.save(new UserEntity(
                id,
                null,
                email,
                role.name() + " User",
                role,
                AccountStatus.ACTIVE,
                passwordEncoder.encode(TEST_PASSWORD),
                totpService.encryptSecret(totpSecret),
                true,
                Instant.now()));
        return new AdminSeed(id, email, totpSecret);
    }

    private Cookie[] loginAdmin(AdminSeed admin) throws Exception {
        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");
        String totpCode = totpService.generateCurrentCode(admin.totpSecret());
        MvcResult res = mockMvc.perform(post("/api/admin/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", admin.email(), "password", TEST_PASSWORD, "totpCode", totpCode))))
                .andExpect(status().isOk())
                .andReturn();
        return res.getResponse().getCookies();
    }

    private Cookie[] loginTechnician(String phoneE164) throws Exception {
        CsrfPair csrf = fetchCsrf("/api/technician/auth/csrf");
        MvcResult res = mockMvc.perform(post("/api/technician/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("phoneE164", phoneE164, "password", TEST_PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return res.getResponse().getCookies();
    }

    private CsrfPair fetchCsrf(String endpoint) throws Exception {
        MvcResult result =
                mockMvc.perform(get(endpoint)).andExpect(status().isOk()).andReturn();
        String token = objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        return new CsrfPair(token, cookie);
    }

    private Cookie[] withCsrf(Cookie[] sessionCookies, CsrfPair csrf) {
        List<Cookie> merged = new ArrayList<>();
        for (Cookie c : sessionCookies) {
            if (!"XSRF-TOKEN".equals(c.getName())) {
                merged.add(c);
            }
        }
        merged.add(csrf.cookie());
        return merged.toArray(new Cookie[0]);
    }

    private record AdminSeed(UUID id, String email, String totpSecret) {}

    private record CsrfPair(String token, Cookie cookie) {}
}
