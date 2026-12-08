# `shared` Infrastructure Package

## Responsibility

Holds cross-cutting platform primitives with zero business logic: fail-fast `@ConfigurationProperties`, Spring Security deny-by-default filter chain, CSRF/CORS/headers config, correlation IDs, structured JSON log PII/GPS/credential redaction, global exception handling, OpenAPI metadata, sliding-window login rate limiter, and public runtime flag lookup (`platform_runtime_flags`).

## Boundaries

- Never imports domain entities, repositories, or application services from any domain module.
- Interacts with `identity` only through the `ChannelTokenVerifier` SPI interface.
