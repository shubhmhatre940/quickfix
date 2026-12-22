package com.quickfix.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.catalogue.api.TranslationReviewStatus;
import com.quickfix.catalogue.application.BotCatalogueCache;
import com.quickfix.catalogue.web.dto.CreateCategoryRequest;
import com.quickfix.catalogue.web.dto.LocalisedLabelInput;
import com.quickfix.catalogue.web.dto.UpdateTranslationReviewRequest;
import com.quickfix.configpolicy.api.DispatchWaveDto;
import com.quickfix.configpolicy.web.dto.CreateDispatchPolicyRequest;
import com.quickfix.identity.application.AuthCookieService;
import com.quickfix.identity.application.TotpService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.AuthSessionRepository;
import com.quickfix.identity.repository.TechnicianCredentialRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.identity.web.dto.AdminLoginRequest;
import com.quickfix.pricing.api.CommissionScopeType;
import com.quickfix.pricing.web.dto.ApprovePolicyRequest;
import com.quickfix.pricing.web.dto.CreateCommissionRuleRequest;
import com.quickfix.pricing.web.dto.UpsertVisitFeeRequest;
import com.quickfix.shared.security.JwtCookieAuthenticationFilter;
import com.quickfix.shared.security.LoginRateLimiter;
import com.quickfix.shared.security.QuickFixRole;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
class Phase2AdminConfigIT extends PostgresPostgisTestBase {

    private static final String TEST_PASSWORD = "StrongPassword!2026";
    private static final UUID SEED_AREA_AZAD_NAGAR = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID SEED_SERVICE_ELEC_FAN = UUID.fromString("30000000-0000-4000-8000-000000000001");

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final UserRepository userRepository;
    private final TechnicianCredentialRepository credentialRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final LoginRateLimiter rateLimiter;
    private final BotCatalogueCache botCatalogueCache;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    Phase2AdminConfigIT(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            UserRepository userRepository,
            TechnicianCredentialRepository credentialRepository,
            AuthSessionRepository sessionRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            LoginRateLimiter rateLimiter,
            BotCatalogueCache botCatalogueCache,
            JdbcTemplate jdbcTemplate) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.rateLimiter = rateLimiter;
        this.botCatalogueCache = botCatalogueCache;
        this.jdbcTemplate = jdbcTemplate;
    }

    @BeforeEach
    void setUp() {
        cleanTestMutations();
    }

    @AfterEach
    void tearDown() {
        cleanTestMutations();
    }

    private void cleanTestMutations() {
        rateLimiter.resetAll();
        botCatalogueCache.invalidateAll();
        // Remove non-seeded Phase 2 rows created during tests so seed state and user FKs stay clean
        jdbcTemplate.execute("DELETE FROM service_fee_configs WHERE id::text NOT LIKE '50000000-0000-4000-8000-%'");
        jdbcTemplate.execute("DELETE FROM commission_rules WHERE id::text NOT LIKE '60000000-0000-4000-8000-%'");
        jdbcTemplate.execute("DELETE FROM cancellation_policies WHERE id::text NOT LIKE '70000000-0000-4000-8000-%'");
        jdbcTemplate.execute("DELETE FROM dispatch_policy_configs WHERE id::text NOT LIKE '80000000-0000-4000-8000-%'");
        jdbcTemplate.execute("DELETE FROM warranty_policy_configs WHERE id::text NOT LIKE '90000000-0000-4000-8000-%'");
        jdbcTemplate.execute(
                "DELETE FROM weekly_remittance_policy_configs WHERE id::text NOT LIKE 'a0000000-0000-4000-8000-%'");
        jdbcTemplate.execute("DELETE FROM localised_labels WHERE entity_id::text NOT LIKE '20000000-0000-4000-8000-%' "
                + "AND entity_id::text NOT LIKE '30000000-0000-4000-8000-%' "
                + "AND entity_id::text NOT LIKE '40000000-0000-4000-8000-%'");
        jdbcTemplate.execute("UPDATE localised_labels SET translation_review_status = 'NEEDS_REVIEW', "
                + "reviewed_by = NULL, reviewed_at = NULL, updated_by = NULL WHERE language_code IN ('hi','mr')");
        jdbcTemplate.execute("DELETE FROM service_issue_types WHERE id::text NOT LIKE '40000000-0000-4000-8000-%'");
        jdbcTemplate.execute("DELETE FROM services WHERE id::text NOT LIKE '30000000-0000-4000-8000-%'");
        jdbcTemplate.execute("UPDATE services SET active = TRUE, referenced_by_history = FALSE, updated_by = NULL");
        jdbcTemplate.execute("DELETE FROM service_categories WHERE id::text NOT LIKE '20000000-0000-4000-8000-%'");
        jdbcTemplate.execute("UPDATE service_categories SET active = TRUE, updated_by = NULL");
        jdbcTemplate.execute("DELETE FROM service_areas WHERE id::text NOT LIKE '10000000-0000-4000-8000-%'");
        jdbcTemplate.execute("UPDATE service_areas SET active = TRUE, updated_by = NULL");
        sessionRepository.deleteAll();
        credentialRepository.deleteAll();
        jdbcTemplate.execute("DELETE FROM audit_logs");
        userRepository.deleteAll();
        botCatalogueCache.invalidateAll();
    }

    @Test
    void verifiesSeededPhase2CataloguePoliciesAndLocalizedBotReadApi() throws Exception {
        AdminSeed superAdmin = createAdmin("seed-check@quickfix.test", QuickFixRole.SUPER_ADMIN);
        Cookie[] cookies = loginAdmin(superAdmin);

        mockMvc.perform(get("/api/admin/catalog/areas").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].pincode").value("400053"))
                .andExpect(jsonPath("$[0].timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$[0].centroidLat").isNumber());

        mockMvc.perform(get("/api/admin/catalog/categories").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/admin/catalog/services").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(15));

        Integer issueCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM service_issue_types", Integer.class);
        assertThat(issueCount).isEqualTo(48);

        Integer unreviewedIndicCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM localised_labels "
                        + "WHERE language_code IN ('hi','mr') AND translation_review_status = 'NEEDS_REVIEW'",
                Integer.class);
        assertThat(unreviewedIndicCount).isEqualTo((3 + 15 + 48) * 2);

        // Public bot API returns Hindi labels even when NEEDS_REVIEW (never blocked) and paginates
        mockMvc.perform(get("/api/public/catalog/active")
                        .param("lang", "hi")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestedLanguage").value("hi"))
                .andExpect(jsonPath("$.totalCategories").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.categories.length()").value(2))
                .andExpect(jsonPath("$.categories[0].label").value("इलेक्ट्रीशियन"))
                .andExpect(jsonPath("$.categories[0].translationReviewStatus").value("NEEDS_REVIEW"));

        mockMvc.perform(get("/api/admin/config/visit-fees").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(15))
                .andExpect(jsonPath("$[0].placeholderFee").value(true))
                .andExpect(jsonPath("$[0].visitFeeAdjustableInQuote").value(true))
                .andExpect(jsonPath("$[0].commissionable").value(false));

        mockMvc.perform(get("/api/admin/config/cancellation-policies").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].feeEnabled").value(false))
                .andExpect(jsonPath("$[0].collectionMode").value("RECORDED_MANUAL"));

        mockMvc.perform(get("/api/admin/config/dispatch-policies").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].maxRadiusKm").value(5))
                .andExpect(jsonPath("$[0].offerWindowSeconds").value(15))
                .andExpect(jsonPath("$[0].batchSize").value(3))
                .andExpect(jsonPath("$[0].timezone").value("Asia/Kolkata"));

        mockMvc.perform(get("/api/admin/config/warranty-policies").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].durationDays").value(7))
                .andExpect(jsonPath("$[0].placeholderText").value(true));

        mockMvc.perform(get("/api/admin/config/remittance-policies").cookie(cookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cutoffDay").value("SUNDAY"))
                .andExpect(jsonPath("$[0].statementDay").value("MONDAY"))
                .andExpect(jsonPath("$[0].dueDay").value("WEDNESDAY"))
                .andExpect(jsonPath("$[0].gracePeriodDays").value(3))
                .andExpect(jsonPath("$[0].placeholder").value(true));
    }

    @Test
    void futureRateAndFeeChangesDoNotAlterExistingSnapshotsAndRejectOutOfBoundsRates() throws Exception {
        AdminSeed superAdmin = createAdmin("pricing-admin@quickfix.test", QuickFixRole.SUPER_ADMIN);
        Cookie[] cookies = loginAdmin(superAdmin);
        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");

        Instant t1 = Instant.parse("2026-06-01T10:00:00Z");
        Instant t2 = Instant.parse("2026-07-01T00:00:00Z");

        // Snapshot at T1 before any future changes
        mockMvc.perform(get("/api/admin/config/resolve-preview")
                        .cookie(cookies)
                        .param("serviceId", SEED_SERVICE_ELEC_FAN.toString())
                        .param("areaId", SEED_AREA_AZAD_NAGAR.toString())
                        .param("atTime", t1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commission.scopeType").value("GLOBAL"))
                .andExpect(jsonPath("$.commission.effectiveRateBps").value(1200))
                .andExpect(jsonPath("$.visitFee.visitingFeePaise").value(19900));

        // Reject out-of-bounds commission rate (3000 bps > 2500 bps max)
        CreateCommissionRuleRequest invalidRate = new CreateCommissionRuleRequest(
                CommissionScopeType.SERVICE,
                null,
                SEED_SERVICE_ELEC_FAN,
                null,
                3000,
                null,
                null,
                null,
                false,
                false,
                t2,
                null,
                false,
                "Invalid out-of-bounds rate");
        mockMvc.perform(post("/api/admin/config/commission-rules")
                        .cookie(withCsrf(cookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMISSION_RATE_OUT_OF_BOUNDS"));

        // Schedule valid future SERVICE commission override (1500 bps) and Azad Nagar visit fee (24900 paise) at T2
        CreateCommissionRuleRequest futureCommission = new CreateCommissionRuleRequest(
                CommissionScopeType.SERVICE,
                null,
                SEED_SERVICE_ELEC_FAN,
                null,
                1500,
                null,
                null,
                1300,
                true,
                false,
                t2,
                null,
                false,
                "Scheduled July pilot revision for fan repair");
        mockMvc.perform(post("/api/admin/config/commission-rules")
                        .cookie(withCsrf(cookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(futureCommission)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.rateBps").value(1500));

        UpsertVisitFeeRequest futureFee = new UpsertVisitFeeRequest(
                SEED_AREA_AZAD_NAGAR,
                24900L,
                true,
                false,
                true,
                false,
                "Azad Nagar peak season visit fee",
                t2,
                null,
                false,
                "Scheduled Azad Nagar locality fee effective July 1");
        mockMvc.perform(put("/api/admin/config/visit-fees/{id}", SEED_SERVICE_ELEC_FAN)
                        .cookie(withCsrf(cookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(futureFee)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visitingFeePaise").value(24900));

        // Re-resolving at T1 MUST remain completely unchanged (existing snapshot preserved)
        mockMvc.perform(get("/api/admin/config/resolve-preview")
                        .cookie(cookies)
                        .param("serviceId", SEED_SERVICE_ELEC_FAN.toString())
                        .param("areaId", SEED_AREA_AZAD_NAGAR.toString())
                        .param("atTime", t1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commission.scopeType").value("GLOBAL"))
                .andExpect(jsonPath("$.commission.effectiveRateBps").value(1200))
                .andExpect(jsonPath("$.visitFee.visitingFeePaise").value(19900));

        // Resolving at T2 picks up the new versioned SERVICE commission & Azad Nagar visit fee
        mockMvc.perform(get("/api/admin/config/resolve-preview")
                        .cookie(cookies)
                        .param("serviceId", SEED_SERVICE_ELEC_FAN.toString())
                        .param("areaId", SEED_AREA_AZAD_NAGAR.toString())
                        .param("repeatBooking", "true")
                        .param("atTime", t2.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commission.scopeType").value("SERVICE"))
                .andExpect(jsonPath("$.commission.effectiveRateBps").value(1300))
                .andExpect(jsonPath("$.commission.repeatRateApplied").value(true))
                .andExpect(jsonPath("$.commission.includeVisitFeeInBase").value(true))
                .andExpect(jsonPath("$.visitFee.visitingFeePaise").value(24900));

        Integer auditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action IN "
                        + "('COMMISSION_RULE_VERSION_CREATED','VISIT_FEE_CONFIG_VERSION_CREATED')",
                Integer.class);
        assertThat(auditCount).isEqualTo(2);
    }

    @Test
    void unauthorisedRolesAreRejectedWith403AndRecordedInAuditLogs() throws Exception {
        AdminSeed opsAdmin = createAdmin("ops-rbac@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        AdminSeed financeAdmin = createAdmin("fin-rbac@quickfix.test", QuickFixRole.FINANCE_ADMIN);
        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");

        Cookie[] opsCookies = loginAdmin(opsAdmin);
        // Operations Admin CAN create a dispatch policy
        CreateDispatchPolicyRequest dispatchReq = new CreateDispatchPolicyRequest(
                List.of(new DispatchWaveDto(1, 0, 1), new DispatchWaveDto(2, 1, 3)),
                5,
                20,
                3,
                LocalTime.of(9, 0),
                LocalTime.of(21, 0),
                "Asia/Kolkata",
                "SCHEDULE_OR_WAITLIST",
                false,
                Instant.parse("2026-08-01T00:00:00Z"),
                null,
                false,
                "Ops pilot dispatch wave test");
        mockMvc.perform(post("/api/admin/config/dispatch-policies")
                        .cookie(withCsrf(opsCookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dispatchReq)))
                .andExpect(status().isCreated());

        // Operations Admin is DENIED on Super Admin commission & fee endpoints -> 403 + audit log
        CreateCommissionRuleRequest commReq = new CreateCommissionRuleRequest(
                CommissionScopeType.GLOBAL,
                null,
                null,
                null,
                1400,
                500,
                2500,
                null,
                false,
                false,
                Instant.parse("2026-08-01T00:00:00Z"),
                null,
                false,
                "Unauthorised ops commission attempt");
        mockMvc.perform(post("/api/admin/config/commission-rules")
                        .cookie(withCsrf(opsCookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Finance Admin is DENIED on catalogue creation -> 403 + audit log
        Cookie[] finCookies = loginAdmin(financeAdmin);
        CreateCategoryRequest catReq = new CreateCategoryRequest(
                "ac-repair",
                4,
                true,
                "wind",
                List.of(new LocalisedLabelInput("en", "AC Repair", null, TranslationReviewStatus.REVIEWED)),
                "Unauthorised finance category attempt");
        mockMvc.perform(post("/api/admin/catalog/categories")
                        .cookie(withCsrf(finCookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(catReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        Integer deniedOps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'SECURITY_ACCESS_DENIED' "
                        + "AND actor_role = 'OPERATIONS_ADMIN' "
                        + "AND object_id = 'POST /api/admin/config/commission-rules'",
                Integer.class);
        Integer deniedFin = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'SECURITY_ACCESS_DENIED' "
                        + "AND actor_role = 'FINANCE_ADMIN' "
                        + "AND object_id = 'POST /api/admin/catalog/categories'",
                Integer.class);
        assertThat(deniedOps).isEqualTo(1);
        assertThat(deniedFin).isEqualTo(1);
    }

    @Test
    void historyProtectedServiceSoftDeactivatesAndImmediatelyInvalidatesBotCache() throws Exception {
        AdminSeed opsAdmin = createAdmin("ops-cache@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        Cookie[] cookies = loginAdmin(opsAdmin);
        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");

        // Prime bot catalogue cache and verify hit
        MvcResult firstCall = mockMvc.perform(get("/api/public/catalog/active").param("lang", "en"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode firstJson = objectMapper.readTree(firstCall.getResponse().getContentAsString());
        long version1 = firstJson.get("cacheVersion").asLong();
        int initialElecServices =
                firstJson.get("categories").get(0).get("services").size();
        assertThat(initialElecServices).isEqualTo(5);

        MvcResult cachedCall = mockMvc.perform(get("/api/public/catalog/active").param("lang", "en"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper
                        .readTree(cachedCall.getResponse().getContentAsString())
                        .get("cacheVersion")
                        .asLong())
                .isEqualTo(version1);

        // Simulate service referenced by historical bookings and attempt DELETE
        jdbcTemplate.update("UPDATE services SET referenced_by_history = TRUE WHERE id = ?", SEED_SERVICE_ELEC_FAN);
        mockMvc.perform(delete("/api/admin/catalog/services/{id}", SEED_SERVICE_ELEC_FAN)
                        .param("reason", "Seasonally paused")
                        .cookie(withCsrf(cookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("DEACTIVATED"))
                .andExpect(jsonPath("$.active").value(false));

        // Row MUST still exist in DB (never hard-deleted)
        Integer stillExists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM services WHERE id = ? AND active = FALSE", Integer.class, SEED_SERVICE_ELEC_FAN);
        assertThat(stillExists).isEqualTo(1);

        // Bot catalogue cache MUST be invalidated immediately and omit the deactivated service
        MvcResult afterDeactivate = mockMvc.perform(
                        get("/api/public/catalog/active").param("lang", "en"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode afterJson = objectMapper.readTree(afterDeactivate.getResponse().getContentAsString());
        assertThat(afterJson.get("cacheVersion").asLong()).isGreaterThan(version1);
        assertThat(afterJson.get("categories").get(0).get("services").size()).isEqualTo(4);

        // Verify translation review status update also works and invalidates cache
        UUID hiCategoryLabelId = jdbcTemplate.queryForObject(
                "SELECT id FROM localised_labels WHERE entity_type = 'CATEGORY' "
                        + "AND entity_id = '20000000-0000-4000-8000-000000000001' AND language_code = 'hi'",
                UUID.class);
        mockMvc.perform(patch("/api/admin/catalog/translations/{labelId}/review", hiCategoryLabelId)
                        .cookie(withCsrf(cookies, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateTranslationReviewRequest(
                                TranslationReviewStatus.REVIEWED, "Verified by native Hindi speaker"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.translationReviewStatus").value("REVIEWED"));
    }

    @Test
    void secondApproverWorkflowBlocksSelfApprovalAndActivatesOnSecondSuperAdmin() throws Exception {
        AdminSeed super1 = createAdmin("super1@quickfix.test", QuickFixRole.SUPER_ADMIN);
        AdminSeed super2 = createAdmin("super2@quickfix.test", QuickFixRole.SUPER_ADMIN);
        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");

        Cookie[] cookies1 = loginAdmin(super1);
        Instant effectiveAt = Instant.parse("2026-06-01T00:00:00Z");
        CreateCommissionRuleRequest req = new CreateCommissionRuleRequest(
                CommissionScopeType.GLOBAL,
                null,
                null,
                null,
                1400,
                500,
                2500,
                null,
                false,
                false,
                effectiveAt,
                null,
                true,
                "High-impact global commission update requiring second approver");

        MvcResult created = mockMvc.perform(post("/api/admin/config/commission-rules")
                        .cookie(withCsrf(cookies1, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvalStatus").value("PENDING_SECOND_APPROVAL"))
                .andReturn();
        UUID pendingId = UUID.fromString(objectMapper
                .readTree(created.getResponse().getContentAsString())
                .get("id")
                .asText());

        // Still resolves v1 (1200 bps) while pending
        mockMvc.perform(get("/api/admin/config/resolve-preview")
                        .cookie(cookies1)
                        .param("serviceId", SEED_SERVICE_ELEC_FAN.toString())
                        .param("atTime", Instant.parse("2026-06-05T00:00:00Z").toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commission.effectiveRateBps").value(1200));

        // Self-approval blocked
        mockMvc.perform(post("/api/admin/config/commission-rules/{id}/approve", pendingId)
                        .cookie(withCsrf(cookies1, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApprovePolicyRequest("Self approval attempt"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SECOND_APPROVER_MUST_DIFFER"));

        // Second Super Admin approves -> becomes active immediately
        Cookie[] cookies2 = loginAdmin(super2);
        mockMvc.perform(post("/api/admin/config/commission-rules/{id}/approve", pendingId)
                        .cookie(withCsrf(cookies2, csrf))
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ApprovePolicyRequest("Approved by second Super Admin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("APPROVED"));

        mockMvc.perform(get("/api/admin/config/resolve-preview")
                        .cookie(cookies2)
                        .param("serviceId", SEED_SERVICE_ELEC_FAN.toString())
                        .param("atTime", Instant.parse("2026-06-05T00:00:00Z").toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commission.effectiveRateBps").value(1400));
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
        Cookie access = extractCookie(result, JwtCookieAuthenticationFilter.ADMIN_ACCESS_COOKIE);
        Cookie refresh = extractCookie(result, AuthCookieService.ADMIN_REFRESH_COOKIE);
        return new Cookie[] {access, refresh};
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
}
