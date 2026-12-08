package com.quickfix.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.identity.application.AuthCookieService;
import com.quickfix.identity.application.TotpService;
import com.quickfix.identity.domain.AccountStatus;
import com.quickfix.identity.domain.TechnicianCredentialEntity;
import com.quickfix.identity.domain.UserEntity;
import com.quickfix.identity.repository.AuthSessionRepository;
import com.quickfix.identity.repository.TechnicianCredentialRepository;
import com.quickfix.identity.repository.UserRepository;
import com.quickfix.identity.web.dto.AdminLoginRequest;
import com.quickfix.identity.web.dto.TechnicianLoginRequest;
import com.quickfix.shared.security.JwtCookieAuthenticationFilter;
import com.quickfix.shared.security.LoginRateLimiter;
import com.quickfix.shared.security.QuickFixRole;
import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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
class AuthAndRbacIT extends PostgresPostgisTestBase {

    private static final String TEST_PASSWORD = "StrongPassword!2026";

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final UserRepository userRepository;
    private final TechnicianCredentialRepository credentialRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totpService;
    private final LoginRateLimiter rateLimiter;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    AuthAndRbacIT(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            UserRepository userRepository,
            TechnicianCredentialRepository credentialRepository,
            AuthSessionRepository sessionRepository,
            PasswordEncoder passwordEncoder,
            TotpService totpService,
            LoginRateLimiter rateLimiter,
            JdbcTemplate jdbcTemplate) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.userRepository = userRepository;
        this.credentialRepository = credentialRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.totpService = totpService;
        this.rateLimiter = rateLimiter;
        this.jdbcTemplate = jdbcTemplate;
    }

    @BeforeEach
    void resetState() {
        rateLimiter.resetAll();
        sessionRepository.deleteAll();
        credentialRepository.deleteAll();
        jdbcTemplate.execute("DELETE FROM audit_logs");
        userRepository.deleteAll();
    }

    @Test
    void verifiesPostgisFlywayHealthRuntimeFlagsAndSecurityHeaders() throws Exception {
        String postgisVersion = jdbcTemplate.queryForObject("SELECT PostGIS_Version()", String.class);
        assertThat(postgisVersion).isNotBlank();

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/public/runtime-status"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(jsonPath("$.testModeBannerEnabled").value(true))
                .andExpect(jsonPath("$.platformTimezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.supportedLanguages[0]").value("en"));
    }

    @Test
    void unauthenticatedRequestsReceive401AndUnknownRoutesAreDenied() throws Exception {
        mockMvc.perform(get("/api/admin/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());

        mockMvc.perform(get("/api/admin/config/status")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/audit/logs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/technician/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/unknown/route")).andExpect(status().isUnauthorized());
    }

    @Test
    void csrfProtectionRejectsMutatingRequestsWithoutToken() throws Exception {
        AdminSeed superAdmin = createAdmin("csrf-admin@quickfix.test", QuickFixRole.SUPER_ADMIN);
        AdminLoginRequest req = new AdminLoginRequest(
                superAdmin.email(), TEST_PASSWORD, totpService.generateCurrentCode(superAdmin.totpSecret()));

        mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void enforcesRbacAcrossAllRolesAndIsolatesAdminAndTechnicianChannels() throws Exception {
        AdminSeed superAdmin = createAdmin("super@quickfix.test", QuickFixRole.SUPER_ADMIN);
        AdminSeed opsAdmin = createAdmin("ops@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        AdminSeed financeAdmin = createAdmin("finance@quickfix.test", QuickFixRole.FINANCE_ADMIN);
        AdminSeed supportAgent = createAdmin("support@quickfix.test", QuickFixRole.SUPPORT_AGENT);
        AdminSeed analyst = createAdmin("analyst@quickfix.test", QuickFixRole.READ_ONLY_ANALYST);
        String techPhone = createTechnician("+919000000101", AccountStatus.ACTIVE);

        Cookie[] superCookies = loginAdmin(superAdmin);
        mockMvc.perform(get("/api/admin/overview").cookie(superCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/config/status").cookie(superCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/finance/status").cookie(superCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/operations/status").cookie(superCookies))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/support/status").cookie(superCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/audit/logs").cookie(superCookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("ADMIN_LOGIN_SUCCESS"));
        // Admin cookie cannot authenticate on Technician namespace
        mockMvc.perform(get("/api/technician/me").cookie(superCookies)).andExpect(status().isUnauthorized());

        Cookie[] financeCookies = loginAdmin(financeAdmin);
        mockMvc.perform(get("/api/admin/finance/status").cookie(financeCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/config/status").cookie(financeCookies)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/operations/status").cookie(financeCookies))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/audit/logs").cookie(financeCookies)).andExpect(status().isForbidden());

        Cookie[] opsCookies = loginAdmin(opsAdmin);
        mockMvc.perform(get("/api/admin/operations/status").cookie(opsCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/support/status").cookie(opsCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/config/status").cookie(opsCookies)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/finance/status").cookie(opsCookies)).andExpect(status().isForbidden());

        Cookie[] supportCookies = loginAdmin(supportAgent);
        mockMvc.perform(get("/api/admin/support/status").cookie(supportCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/config/status").cookie(supportCookies)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/finance/status").cookie(supportCookies)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/operations/status").cookie(supportCookies))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/audit/logs").cookie(supportCookies)).andExpect(status().isForbidden());

        Cookie[] analystCookies = loginAdmin(analyst);
        mockMvc.perform(get("/api/admin/overview").cookie(analystCookies)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/config/status").cookie(analystCookies)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/audit/logs").cookie(analystCookies)).andExpect(status().isForbidden());

        Cookie[] techCookies = loginTechnician(techPhone);
        mockMvc.perform(get("/api/technician/me").cookie(techCookies))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TECHNICIAN"));
        // Technician cookie cannot authenticate on Admin namespace
        mockMvc.perform(get("/api/admin/overview").cookie(techCookies)).andExpect(status().isUnauthorized());
    }

    @Test
    void rotatesRefreshTokensAndRevokesFamilyOnReuseAttempt() throws Exception {
        AdminSeed superAdmin = createAdmin("rotate@quickfix.test", QuickFixRole.SUPER_ADMIN);
        Cookie[] initialCookies = loginAdmin(superAdmin);
        Cookie initialRefresh = findCookie(initialCookies, AuthCookieService.ADMIN_REFRESH_COOKIE);

        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");
        MvcResult rotatedResult = mockMvc.perform(post("/api/admin/auth/refresh")
                        .cookie(csrf.cookie(), initialRefresh)
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk())
                .andReturn();

        Cookie rotatedRefresh = extractCookieFromSetCookie(rotatedResult, AuthCookieService.ADMIN_REFRESH_COOKIE);
        assertThat(rotatedRefresh.getValue()).isNotEqualTo(initialRefresh.getValue());

        // Replay the revoked initial refresh token -> must reject and revoke whole family
        mockMvc.perform(post("/api/admin/auth/refresh")
                        .cookie(csrf.cookie(), initialRefresh)
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSED"));

        // Even the newly rotated refresh token must now be invalid because the family was revoked
        mockMvc.perform(post("/api/admin/auth/refresh")
                        .cookie(csrf.cookie(), rotatedRefresh)
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isUnauthorized());

        Integer reuseAudits = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = 'REFRESH_TOKEN_REUSE_DETECTED'", Integer.class);
        assertThat(reuseAudits).isEqualTo(2);
    }

    @Test
    void locksAccountAfterRepeatedFailedLoginsAndExportsOpenApiContract() throws Exception {
        AdminSeed admin = createAdmin("lockout@quickfix.test", QuickFixRole.OPERATIONS_ADMIN);
        CsrfPair csrf = fetchCsrf("/api/admin/auth/csrf");

        for (int i = 0; i < 5; i++) {
            AdminLoginRequest badReq = new AdminLoginRequest(admin.email(), "WrongPassword!9", "123456");
            mockMvc.perform(post("/api/admin/auth/login")
                            .cookie(csrf.cookie())
                            .header("X-XSRF-TOKEN", csrf.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(badReq)))
                    .andExpect(status().isUnauthorized());
        }

        AdminLoginRequest validAfterLock = new AdminLoginRequest(
                admin.email(), TEST_PASSWORD, totpService.generateCurrentCode(admin.totpSecret()));
        mockMvc.perform(post("/api/admin/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validAfterLock)))
                .andExpect(status().isLocked())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        // Verify OpenAPI JSON endpoint is generated and covers both namespaces
        MvcResult openApiResult = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths['/api/admin/auth/login']").exists())
                .andExpect(jsonPath("$.paths['/api/technician/auth/login']").exists())
                .andReturn();

        Path contractPath = Path.of("../../docs/api-contracts/openapi.json");
        if (Files.exists(contractPath.getParent())) {
            String prettyJson = objectMapper
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(
                            objectMapper.readTree(openApiResult.getResponse().getContentAsString()));
            Files.writeString(contractPath, prettyJson + "\n");
        }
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

    private String createTechnician(String phoneE164, AccountStatus status) {
        UUID id = UUID.randomUUID();
        UserEntity tech = new UserEntity(
                id, phoneE164, null, "Test Tech", QuickFixRole.TECHNICIAN, status, null, null, false, Instant.now());
        userRepository.save(tech);
        credentialRepository.save(new TechnicianCredentialEntity(
                UUID.randomUUID(), id, passwordEncoder.encode(TEST_PASSWORD), Instant.now()));
        return phoneE164;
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

        Cookie access = extractCookieFromSetCookie(result, JwtCookieAuthenticationFilter.ADMIN_ACCESS_COOKIE);
        Cookie refresh = extractCookieFromSetCookie(result, AuthCookieService.ADMIN_REFRESH_COOKIE);
        return new Cookie[] {access, refresh};
    }

    private Cookie[] loginTechnician(String phoneE164) throws Exception {
        CsrfPair csrf = fetchCsrf("/api/technician/auth/csrf");
        TechnicianLoginRequest req = new TechnicianLoginRequest(phoneE164, TEST_PASSWORD);
        MvcResult result = mockMvc.perform(post("/api/technician/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie access = extractCookieFromSetCookie(result, JwtCookieAuthenticationFilter.TECH_ACCESS_COOKIE);
        Cookie refresh = extractCookieFromSetCookie(result, AuthCookieService.TECH_REFRESH_COOKIE);
        return new Cookie[] {access, refresh};
    }

    private CsrfPair fetchCsrf(String endpoint) throws Exception {
        MvcResult result =
                mockMvc.perform(get(endpoint)).andExpect(status().isOk()).andReturn();
        Cookie xsrfCookie = extractCookieFromSetCookie(result, "XSRF-TOKEN");
        String token = objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();
        return new CsrfPair(xsrfCookie, token);
    }

    private Cookie extractCookieFromSetCookie(MvcResult result, String name) {
        List<String> headers = result.getResponse().getHeaders("Set-Cookie");
        for (String headerValue : headers) {
            if (headerValue.startsWith(name + "=")) {
                String value = headerValue.substring(name.length() + 1).split(";", 2)[0];
                if (!"XSRF-TOKEN".equals(name)) {
                    assertThat(headerValue).containsIgnoringCase("HttpOnly");
                    assertThat(headerValue).containsIgnoringCase("SameSite=");
                }
                return new Cookie(name, value);
            }
        }
        throw new AssertionError("Expected Set-Cookie header for " + name + " in " + headers);
    }

    private Cookie findCookie(Cookie[] cookies, String name) {
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie;
            }
        }
        throw new AssertionError("Cookie not found: " + name);
    }

    private record AdminSeed(String email, String totpSecret) {}

    private record CsrfPair(Cookie cookie, String token) {}
}
