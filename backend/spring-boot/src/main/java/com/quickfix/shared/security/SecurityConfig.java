package com.quickfix.shared.security;

import com.quickfix.shared.config.QuickFixCorsProperties;
import com.quickfix.shared.config.QuickFixSecurityProperties;
import com.quickfix.shared.error.RestSecurityExceptionHandler;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtCookieAuthenticationFilter jwtCookieAuthenticationFilter;
    private final RestSecurityExceptionHandler restSecurityExceptionHandler;
    private final QuickFixCorsProperties corsProperties;
    private final QuickFixSecurityProperties securityProperties;

    public SecurityConfig(
            JwtCookieAuthenticationFilter jwtCookieAuthenticationFilter,
            RestSecurityExceptionHandler restSecurityExceptionHandler,
            QuickFixCorsProperties corsProperties,
            QuickFixSecurityProperties securityProperties) {
        this.jwtCookieAuthenticationFilter = jwtCookieAuthenticationFilter;
        this.restSecurityExceptionHandler = restSecurityExceptionHandler;
        this.corsProperties = corsProperties;
        this.securityProperties = securityProperties;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookiePath("/");
        csrfRepository.setCookieCustomizer(cookie ->
                cookie.sameSite(securityProperties.cookieSameSite()).secure(securityProperties.cookieSecure()));

        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);

        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/webhooks/whatsapp", "/ws", "/ws/**")
                        .csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(csrfHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(restSecurityExceptionHandler)
                        .accessDeniedHandler(restSecurityExceptionHandler))
                .headers(headers -> headers.contentTypeOptions(cto -> {})
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(ref ->
                                ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .contentSecurityPolicy(csp ->
                                csp.policyDirectives("default-src 'none'; frame-ancestors 'none'; base-uri 'none'"))
                        .permissionsPolicyHeader(permissions ->
                                permissions.policy("geolocation=(), camera=(), microphone=(), payment=()")))
                .authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/public/runtime-status",
                                "/api/public/catalog/active",
                                "/api/public/track/**",
                                "/track/**")
                        .permitAll()
                        .requestMatchers("/ws", "/ws/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/webhooks/whatsapp")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/webhooks/whatsapp")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/auth/csrf", "/api/technician/auth/csrf")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/admin/auth/login",
                                "/api/admin/auth/refresh",
                                "/api/technician/auth/login",
                                "/api/technician/auth/refresh")
                        .permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .permitAll()
                        .requestMatchers("/api/admin/**")
                        .hasAnyRole(
                                QuickFixRole.SUPER_ADMIN.name(),
                                QuickFixRole.OPERATIONS_ADMIN.name(),
                                QuickFixRole.FINANCE_ADMIN.name(),
                                QuickFixRole.SUPPORT_AGENT.name(),
                                QuickFixRole.READ_ONLY_ANALYST.name())
                        .requestMatchers("/api/technician/**", "/api/offers/**", "/api/jobs/**")
                        .hasRole(QuickFixRole.TECHNICIAN.name())
                        .anyRequest()
                        .denyAll())
                .addFilterBefore(jwtCookieAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(corsProperties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN", "X-Correlation-ID"));
        config.setExposedHeaders(List.of("X-Correlation-ID", "Retry-After"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
