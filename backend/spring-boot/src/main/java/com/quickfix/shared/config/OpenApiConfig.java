package com.quickfix.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI quickFixOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("QuickFix Platform API")
                        .version("0.1.0")
                        .description("QuickFix V2.0 modular monolith REST API. Admin and Technician namespaces use"
                                + " isolated HttpOnly cookies with CSRF protection."))
                .components(new Components()
                        .addSecuritySchemes(
                                "adminCookieAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.COOKIE)
                                        .name("QF_ADMIN_ACCESS"))
                        .addSecuritySchemes(
                                "technicianCookieAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.COOKIE)
                                        .name("QF_TECH_ACCESS"))
                        .addSecuritySchemes(
                                "csrfToken",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER)
                                        .name("X-XSRF-TOKEN")));
    }
}
