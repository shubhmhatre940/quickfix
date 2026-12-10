package com.quickfix.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.identity.application.AuthCookieService;
import com.quickfix.identity.application.TotpService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.AuthSessionRepository;
import com.quickfix.identity.repository.TechnicianCredentialRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.identity.web.dto.AdminLoginRequest;
import com.quickfix.identity.web.dto.TechnicianLoginRequest;
import com.quickfix.presence.application.PresenceService;
import com.quickfix.presence.web.dto.GoOnlineRequest;
import com.quickfix.shared.security.JwtCookieAuthenticationFilter;
import com.quickfix.shared.security.LocationRateLimiter;
import com.quickfix.shared.security.LoginRateLimiter;
import com.quickfix.shared.security.QuickFixRole;
import com.quickfix.technician.api.DocumentReviewStatus;
import com.quickfix.technician.api.SkillLevel;
import com.quickfix.technician.api.SupportTicketCategory;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import com.quickfix.technician.web.dto.AcceptTermsRequest;
import com.quickfix.technician.web.dto.CreateSupportTicketRequest;
import com.quickfix.technician.web.dto.CreateTechnicianAccountRequest;
import com.quickfix.technician.web.dto.ReviewDocumentRequest;
import com.quickfix.technician.web.dto.TechnicianAreaInput;
import com.quickfix.technician.web.dto.TechnicianSkillInput;
import com.quickfix.technician.web.dto.UpdateTechnicianProfileRequest;
import com.quickfix.technician.web.dto.UpdateTechnicianVerificationRequest;
import com.quickfix.tracking.application.LocationIngestionService;
import com.quickfix.tracking.web.dto.LocationUpdateRequest;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
class Phase3TechnicianPortalIT extends PostgresPostgisTestBase {

    private static final String TEST_PASSWORD = "StrongPassword!2026";
    private static final String SEED_AGREEMENT = "v1.0-PLACEHOLDER-TEST-MODE";
    private static final UUID SEED_AREA_AZAD_NAGAR = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID SEED_SERVICE_ELEC_FAN = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final byte[] SYNTHETIC_PNG =
            new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01, 0x02};

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final UserRepository userRepository;
    private final TechnicianCredentialRepository credentialRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final LoginRateLimiter loginRateLimiter;
    private final LocationRateLimiter locationRateLimiter;
    private final PresenceService presenceService;
    private final LocationIngestionService locationIngestionService;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    Phase3TechnicianPortalIT(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            UserRepository userRepository,
            TechnicianCredentialRepository credentialRepository,
            AuthSessionRepository sessionRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            LoginRateLimiter loginRateLimiter,
            LocationRateLimiter locationRateLimiter,
            PresenceService presenceService,
            LocationIngestionService locationIngestionService,
            JdbcTemplate jdbcTemplate) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.loginRateLimiter = loginRateLimiter;
        this.locationRateLimiter = locationRateLimiter;
        this.presenceService = presenceService;
        this.locationIngestionService = locationIngestionService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @BeforeEach
    void setUp() {
        cleanTestState();
    }

    @AfterEach
    void tearDown() {
        cleanTestState();
    }

    private void cleanTestState() {
        loginRateLimiter.resetAll();
        locationRateLimiter.resetAll();
        jdbcTemplate.execute("DELETE FROM technician_location_snapshots");
        jdbcTemplate.execute("DELETE FROM technician_presence");
        jdbcTemplate.execute("DELETE FROM technician_support_tickets");
        jdbcTemplate.execute("DELETE FROM technician_documents");
        jdbcTemplate.execute("DELETE FROM technician_terms_acceptances");
        jdbcTemplate.execute("DELETE FROM technician_service_areas");
        jdbcTemplate.execute("DELETE FROM technician_skills");
        jdbcTemplate.execute("DELETE FROM technicians");
        sessionRepository.deleteAll();
        credentialRepository.deleteAll();
        jdbcTemplate.execute("DELETE FROM audit_logs");
        userRepository.deleteAll();
    }

    @Test
    void enforcesVerificationTermsUploadValidationAndAuditedAdminDocumentAccess() throws Exception {
        AdminSeed opsAdmin = createAdmin("ops-p3@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        Cookie[] adminCookies = loginAdmin(opsAdmin);
        CsrfPair adminCsrf = fetchCsrf("/api/admin/auth/csrf");

        // Operations Admin provisions technician account (starts PENDING & inactive)
        CreateTechnicianAccountRequest createReq = new CreateTechnicianAccountRequest(
                "+919800000101", "Ramesh Electrician", TEST_PASSWORD, "Onboarding pilot technician");
        MvcResult created = mockMvc.perform(post("/api/admin/technicians")
                        .cookie(withCsrf(adminCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.activeStatus").value(false))
                .andReturn();
        UUID techId = UUID.fromString(objectMapper
                .readTree(created.getResponse().getContentAsString())
                .get("userId")
                .asText());

        // Technician signs in and updates profile, skills, service areas, and uploads synthetic PNG
        Cookie[] techCookies = loginTechnician("+919800000101");
        CsrfPair techCsrf = fetchCsrf("/api/technician/auth/csrf");

        UpdateTechnicianProfileRequest profileUpdate = new UpdateTechnicianProfileRequest(
                "Ramesh Electrician",
                6,
                "Certified residential electrician in Azad Nagar",
                "hi",
                "en,hi,mr",
                "Suresh",
                "+919800000199",
                List.of(new TechnicianSkillInput(SEED_SERVICE_ELEC_FAN, SkillLevel.SENIOR)),
                List.of(new TechnicianAreaInput(SEED_AREA_AZAD_NAGAR, 1)));
        mockMvc.perform(patch("/api/technician/me/profile")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills.length()").value(1))
                .andExpect(jsonPath("$.serviceAreas.length()").value(1));

        // Reject spoofed file signature
        MockMultipartFile spoofed =
                new MockMultipartFile("file", "fake.jpg", "image/jpeg", "plain-text-not-jpg".getBytes());
        mockMvc.perform(multipart("/api/technician/me/documents")
                        .file(spoofed)
                        .param("documentType", "GOVERNMENT_ID")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_SIGNATURE"));

        // Accept valid synthetic PNG
        MockMultipartFile validPng = new MockMultipartFile("file", "synthetic-id.png", "image/png", SYNTHETIC_PNG);
        MvcResult uploadResult = mockMvc.perform(multipart("/api/technician/me/documents")
                        .file(validPng)
                        .param("documentType", "GOVERNMENT_ID")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
                .andReturn();
        UUID docId = UUID.fromString(objectMapper
                .readTree(uploadResult.getResponse().getContentAsString())
                .get("id")
                .asText());

        // PENDING technician CANNOT go online
        GoOnlineRequest validFix = new GoOnlineRequest(19.1297, 72.8330, 15.0f, Instant.now(), "BROWSER_GEOLOCATION");
        mockMvc.perform(post("/api/technician/me/online")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validFix)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TECHNICIAN_NOT_ELIGIBLE_ONLINE"));

        // Unauthorised role (FINANCE_ADMIN) MUST get 403 on verification update and private document download
        AdminSeed financeAdmin = createAdmin("fin-p3@quickfix.test", QuickFixRole.FINANCE_ADMIN);
        Cookie[] financeCookies = loginAdmin(financeAdmin);
        mockMvc.perform(get("/api/admin/technicians/{id}/documents/{docId}/download", techId, docId)
                        .cookie(financeCookies))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/technicians/{id}/verification", techId)
                        .cookie(withCsrf(financeCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTechnicianVerificationRequest(
                                TechnicianVerificationStatus.APPROVED, true, "Unauthorised attempt"))))
                .andExpect(status().isForbidden());
        Integer deniedAudits = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'SECURITY_ACCESS_DENIED'", Integer.class);
        assertThat(deniedAudits).isGreaterThanOrEqualTo(2);

        // Admin reviews and downloads private document -> access MUST be logged in audit_logs
        MvcResult download = mockMvc.perform(
                        get("/api/admin/technicians/{id}/documents/{docId}/download", techId, docId)
                                .cookie(adminCookies))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(download.getResponse().getContentAsByteArray()).isEqualTo(SYNTHETIC_PNG);

        Integer docAccessAudits = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'ADMIN_DOCUMENT_ACCESSED' AND object_id = ?",
                Integer.class,
                docId.toString());
        assertThat(docAccessAudits).isEqualTo(1);

        mockMvc.perform(patch("/api/admin/technicians/{id}/documents/{docId}/review", techId, docId)
                        .cookie(withCsrf(adminCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ReviewDocumentRequest(DocumentReviewStatus.APPROVED, "Synthetic test verified"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        // Approve technician, but still block online until terms are accepted
        mockMvc.perform(patch("/api/admin/technicians/{id}/verification", techId)
                        .cookie(withCsrf(adminCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTechnicianVerificationRequest(
                                TechnicianVerificationStatus.APPROVED, true, "Documents verified"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("APPROVED"));

        mockMvc.perform(post("/api/technician/me/online")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validFix)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TECHNICIAN_NOT_ELIGIBLE_ONLINE"));

        // Accept terms -> support ticket works too
        mockMvc.perform(post("/api/technician/me/terms/accept")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AcceptTermsRequest(SEED_AGREEMENT))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agreementVersion").value(SEED_AGREEMENT));

        mockMvc.perform(post("/api/technician/me/support")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSupportTicketRequest(
                                SupportTicketCategory.LOCATION_ISSUE, "Indoor GPS took 20s to lock"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void enforcesPresenceTransitionsLocationValidationThrottlingAndOfflineRejection() throws Exception {
        TechReady tech = provisionApprovedTermsAcceptedTechnician("+919800000102");
        CsrfPair csrf = fetchCsrf("/api/technician/auth/csrf");

        // Invalid transition while OFFLINE (cannot pause when offline)
        mockMvc.perform(post("/api/technician/me/pause")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_PRESENCE_TRANSITION"));

        // Go online with valid initial GPS fix (Azad Nagar)
        Instant t0 = Instant.now().minusSeconds(15);
        GoOnlineRequest goOnline = new GoOnlineRequest(19.1297, 72.8330, 18.0f, t0, "BROWSER_GEOLOCATION");
        mockMvc.perform(post("/api/technician/me/online")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(goOnline)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.online").value(true))
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.locationState").value("LIVE"));

        Integer initialSnapshots = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM technician_location_snapshots WHERE technician_id = ?",
                Integer.class,
                tech.userId());
        assertThat(initialSnapshots).isEqualTo(1);

        // Renew session succeeds
        mockMvc.perform(post("/api/technician/me/online/renew")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.online").value(true));

        // Reject impossible coordinates and old timestamps
        LocationUpdateRequest badCoord =
                new LocationUpdateRequest(95.0, 72.8330, 15.0f, Instant.now(), "BROWSER_GEOLOCATION", null);
        mockMvc.perform(post("/api/technician/me/location")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badCoord)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_COORDINATES"));

        LocationUpdateRequest oldTs = new LocationUpdateRequest(
                19.1310, 72.8330, 15.0f, Instant.now().minusSeconds(300), "BROWSER_GEOLOCATION", null);
        mockMvc.perform(post("/api/technician/me/location")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(oldTs)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("LOCATION_TIMESTAMP_TOO_OLD"));

        // Rapid duplicate update (1s after t0) -> throttled, no extra snapshot row
        LocationUpdateRequest rapid =
                new LocationUpdateRequest(19.1297, 72.8330, 18.0f, t0.plusSeconds(1), "BROWSER_GEOLOCATION", null);
        mockMvc.perform(post("/api/technician/me/location")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rapid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.throttled").value(true))
                .andExpect(jsonPath("$.snapshotStored").value(false));

        // Significant move (~220m north) 10s later with poor accuracy (150m > 100m degraded) -> stored as DEGRADED
        LocationUpdateRequest movedDegraded =
                new LocationUpdateRequest(19.1317, 72.8330, 150.0f, t0.plusSeconds(10), "BROWSER_GEOLOCATION", null);
        mockMvc.perform(post("/api/technician/me/location")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(movedDegraded)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.throttled").value(false))
                .andExpect(jsonPath("$.snapshotStored").value(true))
                .andExpect(jsonPath("$.locationState").value("DEGRADED"));

        Integer afterMoveSnapshots = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM technician_location_snapshots WHERE technician_id = ?",
                Integer.class,
                tech.userId());
        assertThat(afterMoveSnapshots).isEqualTo(2);

        // Pause -> Resume -> Offline
        mockMvc.perform(post("/api/technician/me/pause")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mockMvc.perform(post("/api/technician/me/resume")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        mockMvc.perform(post("/api/technician/me/offline")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFLINE"))
                .andExpect(jsonPath("$.locationState").value("STOPPED"));

        // Location update after OFFLINE MUST be rejected with 409
        LocationUpdateRequest postOffline =
                new LocationUpdateRequest(19.1325, 72.8330, 15.0f, Instant.now(), "BROWSER_GEOLOCATION", null);
        mockMvc.perform(post("/api/technician/me/location")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postOffline)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_OFFLINE"));
    }

    @Test
    void marksStaleExpiresSessionsSuspendsActiveTechAndPurgesOldSnapshotsByRetention() throws Exception {
        TechReady tech = provisionApprovedTermsAcceptedTechnician("+919800000103");
        CsrfPair csrf = fetchCsrf("/api/technician/auth/csrf");

        GoOnlineRequest goOnline = new GoOnlineRequest(19.1297, 72.8330, 12.0f, Instant.now(), "BROWSER_GEOLOCATION");
        mockMvc.perform(post("/api/technician/me/online")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(goOnline)))
                .andExpect(status().isOk());

        // Backdate latest_location_at beyond 45s stale threshold -> sweep marks LOCATION_STALE / STALE
        jdbcTemplate.update(
                "UPDATE technician_presence SET latest_location_at = NOW() - INTERVAL '65 seconds' "
                        + "WHERE technician_id = ?",
                tech.userId());
        PresenceService.MaintenanceSweepResult staleSweep = presenceService.runMaintenanceSweep();
        assertThat(staleSweep.markedStale()).isEqualTo(1);

        mockMvc.perform(get("/api/technician/me/presence").cookie(tech.cookies()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOCATION_STALE"))
                .andExpect(jsonPath("$.locationState").value("STALE"));

        // Admin presence view MUST honestly mark technician stale (never LIVE)
        mockMvc.perform(get("/api/admin/technicians/presence").cookie(tech.adminCookies()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].technicianId").value(tech.userId().toString()))
                .andExpect(jsonPath("$[0].status").value("LOCATION_STALE"))
                .andExpect(jsonPath("$[0].locationState").value("STALE"))
                .andExpect(jsonPath("$[0].stale").value(true));

        // Insert a 45-day-old raw snapshot (older than 30-day retention) and run retention purge
        jdbcTemplate.update(
                "INSERT INTO technician_location_snapshots "
                        + "(id, technician_id, location, accuracy_m, source, location_mode, recorded_at, ingested_at) "
                        + "VALUES (?, ?, ST_SetSRID(ST_MakePoint(72.8330, 19.1297), 4326)::geography, "
                        + "15.0, 'BROWSER_GEOLOCATION', 'WAITING', "
                        + "NOW() - INTERVAL '45 days', NOW() - INTERVAL '45 days')",
                UUID.randomUUID(),
                tech.userId());
        int purged = locationIngestionService.purgeExpiredRawSnapshots();
        assertThat(purged).isEqualTo(1);

        Integer remainingRecent = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM technician_location_snapshots WHERE technician_id = ?",
                Integer.class,
                tech.userId());
        assertThat(remainingRecent).isEqualTo(1);

        Integer retentionAuditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'LOCATION_RETENTION_PURGE'", Integer.class);
        assertThat(retentionAuditCount).isEqualTo(1);

        // Expire session past online_until -> sweep forces OFFLINE / STOPPED
        jdbcTemplate.update(
                "UPDATE technician_presence SET online_until = NOW() - INTERVAL '1 minute' WHERE technician_id = ?",
                tech.userId());
        PresenceService.MaintenanceSweepResult expirySweep = presenceService.runMaintenanceSweep();
        assertThat(expirySweep.expiredSessions()).isEqualTo(1);

        mockMvc.perform(get("/api/technician/me/presence").cookie(tech.cookies()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.online").value(false))
                .andExpect(jsonPath("$.status").value("OFFLINE"))
                .andExpect(jsonPath("$.locationState").value("STOPPED"));

        // Re-online, then admin suspends technician -> immediately SUSPENDED/STOPPED and location rejected
        GoOnlineRequest backOnline = new GoOnlineRequest(19.1297, 72.8330, 14.0f, Instant.now(), "BROWSER_GEOLOCATION");
        mockMvc.perform(post("/api/technician/me/online")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(backOnline)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.online").value(true));

        CsrfPair adminCsrf = fetchCsrf("/api/admin/auth/csrf");
        mockMvc.perform(patch("/api/admin/technicians/{id}/verification", tech.userId())
                        .cookie(withCsrf(tech.adminCookies(), adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTechnicianVerificationRequest(
                                TechnicianVerificationStatus.SUSPENDED, false, "Safety investigation"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("SUSPENDED"));

        mockMvc.perform(get("/api/technician/me/presence").cookie(tech.cookies()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.online").value(false))
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.locationState").value("STOPPED"));

        LocationUpdateRequest postSuspend =
                new LocationUpdateRequest(19.1305, 72.8330, 14.0f, Instant.now(), "BROWSER_GEOLOCATION", null);
        mockMvc.perform(post("/api/technician/me/location")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(postSuspend)))
                .andExpect(status().isConflict());
    }

    @Test
    void rateLimitsExcessiveLocationUpdatesWithRetryAfter() throws Exception {
        TechReady tech = provisionApprovedTermsAcceptedTechnician("+919800000104");
        CsrfPair csrf = fetchCsrf("/api/technician/auth/csrf");

        GoOnlineRequest goOnline = new GoOnlineRequest(19.1297, 72.8330, 12.0f, Instant.now(), "BROWSER_GEOLOCATION");
        mockMvc.perform(post("/api/technician/me/online")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(goOnline)))
                .andExpect(status().isOk());

        // application-test.yml sets quickfix.location-rate-limit.max-requests = 15 per 60s
        LocationUpdateRequest ping =
                new LocationUpdateRequest(19.1297, 72.8330, 12.0f, Instant.now(), "BROWSER_GEOLOCATION", null);
        for (int i = 0; i < 15; i++) {
            mockMvc.perform(post("/api/technician/me/location")
                            .cookie(withCsrf(tech.cookies(), csrf))
                            .header("X-XSRF-TOKEN", csrf.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(ping)))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/technician/me/location")
                        .cookie(withCsrf(tech.cookies(), csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ping)))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("LOCATION_RATE_LIMITED"));
    }

    private TechReady provisionApprovedTermsAcceptedTechnician(String phone) throws Exception {
        AdminSeed opsAdmin = createAdmin("ops-" + UUID.randomUUID() + "@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        Cookie[] adminCookies = loginAdmin(opsAdmin);
        CsrfPair adminCsrf = fetchCsrf("/api/admin/auth/csrf");

        CreateTechnicianAccountRequest createReq =
                new CreateTechnicianAccountRequest(phone, "Verified Tech", TEST_PASSWORD, "Pilot setup");
        MvcResult created = mockMvc.perform(post("/api/admin/technicians")
                        .cookie(withCsrf(adminCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID techId = UUID.fromString(objectMapper
                .readTree(created.getResponse().getContentAsString())
                .get("userId")
                .asText());

        mockMvc.perform(patch("/api/admin/technicians/{id}/verification", techId)
                        .cookie(withCsrf(adminCookies, adminCsrf))
                        .header("X-XSRF-TOKEN", adminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTechnicianVerificationRequest(
                                TechnicianVerificationStatus.APPROVED, true, "Approved for field test"))))
                .andExpect(status().isOk());

        Cookie[] techCookies = loginTechnician(phone);
        CsrfPair techCsrf = fetchCsrf("/api/technician/auth/csrf");
        mockMvc.perform(post("/api/technician/me/terms/accept")
                        .cookie(withCsrf(techCookies, techCsrf))
                        .header("X-XSRF-TOKEN", techCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AcceptTermsRequest(SEED_AGREEMENT))))
                .andExpect(status().isOk());

        return new TechReady(techId, techCookies, adminCookies);
    }

    private AdminSeed createAdmin(String email, QuickFixRole role) {
        String totpSecret = totpService.generateBase32Secret();
        UserEntity user = new UserEntity(
                UUID.randomUUID(),
                null,
                email,
                role.name() + " User",
                role,
                AccountStatus.ACTIVE,
                passwordEncoder.encode(TEST_PASSWORD),
                totpService.encryptSecret(totpSecret),
                true,
                Instant.now());
        userRepository.save(user);
        return new AdminSeed(email, totpSecret);
    }

    private Cookie[] loginAdmin(AdminSeed seed) throws Exception {
        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");
        AdminLoginRequest req =
                new AdminLoginRequest(seed.email(), TEST_PASSWORD, totpService.generateCurrentCode(seed.totpSecret()));
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        return new Cookie[] {
            extractCookie(result, JwtCookieAuthenticationFilter.ADMIN_ACCESS_COOKIE),
            extractCookie(result, AuthCookieService.ADMIN_REFRESH_COOKIE)
        };
    }

    private Cookie[] loginTechnician(String phone) throws Exception {
        CsrfPair csrf = fetchCsrf("/api/technician/auth/csrf");
        TechnicianLoginRequest req = new TechnicianLoginRequest(phone, TEST_PASSWORD);
        MvcResult result = mockMvc.perform(post("/api/technician/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        return new Cookie[] {
            extractCookie(result, JwtCookieAuthenticationFilter.TECH_ACCESS_COOKIE),
            extractCookie(result, AuthCookieService.TECH_REFRESH_COOKIE)
        };
    }

    private Cookie[] withCsrf(Cookie[] sessionCookies, CsrfPair csrf) {
        Cookie[] combined = new Cookie[sessionCookies.length + 1];
        System.arraycopy(sessionCookies, 0, combined, 0, sessionCookies.length);
        combined[sessionCookies.length] = csrf.cookie();
        return combined;
    }

    private CsrfPair fetchCsrf(String endpoint) throws Exception {
        MvcResult result =
                mockMvc.perform(get(endpoint)).andExpect(status().isOk()).andReturn();
        Cookie xsrfCookie = extractCookie(result, "XSRF-TOKEN");
        String token = objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();
        return new CsrfPair(xsrfCookie, token);
    }

    private Cookie extractCookie(MvcResult result, String name) {
        List<String> headers = result.getResponse().getHeaders("Set-Cookie");
        for (String headerValue : headers) {
            if (headerValue.startsWith(name + "=")) {
                String value = headerValue.substring(name.length() + 1).split(";", 2)[0];
                return new Cookie(name, value);
            }
        }
        throw new AssertionError("Expected Set-Cookie header for " + name + " in " + headers);
    }

    private record AdminSeed(String email, String totpSecret) {}

    private record CsrfPair(Cookie cookie, String token) {}

    private record TechReady(UUID userId, Cookie[] cookies, Cookie[] adminCookies) {}
}
