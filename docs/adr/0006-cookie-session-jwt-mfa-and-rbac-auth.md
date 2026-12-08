# ADR-0006: Channel-Isolated Cookie Auth, Admin TOTP MFA, Refresh Rotation, and Deny-by-Default RBAC

- **Status**: Accepted
- **Date**: 2026-12-08
- **Plan Reference**: Plan V2.0, Sections 9.1, 9.4, 12.1, 12.2, 13.1; `docs/decision-register.md` (`FD-13`, `FD-15`)

## Context

QuickFix requires strict privilege isolation between Admin operations (`/api/admin/**`) and Technician portal endpoints (`/api/technician/**`), mandatory MFA for admins, protection against XSS token theft and CSRF, brute-force resilience, and server-side RBAC enforcement with zero trust in client-side role checks.

## Decision

1. **Password hashing**: Use **Argon2id** (`Spring Security Argon2PasswordEncoder`) for all admin and technician passwords. Never store plaintext passwords or log credentials.
2. **Admin TOTP MFA**: Enforce RFC 6238 HMAC-SHA1 6-digit TOTP (30-second period, ±1 step skew window) on admin logins when MFA is enabled, with TOTP secrets encrypted at rest using AES-256-GCM (`totpEncryptionKey` from environment variables). Provide authenticated MFA setup/confirmation endpoints for onboarding.
3. **Channel-isolated HttpOnly cookies + refresh token rotation**:
   - Issue short-lived signed JWT access tokens (`15m` default) in `HttpOnly`, `SameSite=Lax` (configurable `Secure` flag; `true` in staging/production) cookies scoped strictly by path and name:
     - Admin channel: `QF_ADMIN_ACCESS` (`Path=/api/admin`), `QF_ADMIN_REFRESH` (`Path=/api/admin/auth`), signed with `AUTH_ADMIN_TOKEN_SECRET`.
     - Technician channel: `QF_TECH_ACCESS` (`Path=/api/technician`), `QF_TECH_REFRESH` (`Path=/api/technician/auth`), signed with `AUTH_TECH_TOKEN_SECRET`.
   - Persist refresh tokens strictly as **SHA-256 hashes** in `auth_sessions` with `token_family_id`, `channel`, and `expires_at`. Every refresh rotates the token and revokes the previous row; presenting an already-revoked refresh token revokes the entire `token_family_id` (reuse detection) and emits an audit event.
   - Avoid storing privileged session tokens in browser `localStorage`.
4. **CSRF protection**: Because browsers automatically attach auth cookies, enable Spring Security `CookieCsrfTokenRepository.withHttpOnlyFalse()` (`XSRF-TOKEN` cookie validated against `X-XSRF-TOKEN` header) across state-changing requests, with dedicated `/api/admin/auth/csrf` and `/api/technician/auth/csrf` bootstrap endpoints.
5. **Lockout & rate limiting**: Lock accounts for a configurable duration (default `15m`) after repeated failed logins (default `5`), emitting an audit event. Apply per-IP and per-identifier token-bucket rate limiting on login and refresh endpoints returning `429 Too Many Requests` with `Retry-After`.
6. **Deny-by-default RBAC**: Configure Spring Security with `.anyRequest().denyAll()` outside explicit allowlists, enforce channel matching (`/api/admin/**` requires admin channel; `/api/technician/**` requires technician channel), and enforce method-level `@PreAuthorize` on every controller endpoint across `SUPER_ADMIN`, `OPERATIONS_ADMIN`, `FINANCE_ADMIN`, `SUPPORT_AGENT`, `READ_ONLY_ANALYST`, and `TECHNICIAN`.

## Consequences

### Positive
- Prevents XSS exfiltration of access/refresh tokens (`HttpOnly` cookies) and cross-channel token confusion (distinct signing keys, cookie paths, and channel claims).
- Refresh token reuse detection limits the window of compromised refresh cookies.
- Server-side deny-by-default RBAC guarantees unauthenticated calls receive `401` and unauthorised roles receive `403`.

### Negative / Trade-offs
- Cookie-based auth requires strict CORS origin matching with `allowCredentials = true` and SPA CSRF header wiring on every mutating request.
- In-memory rate limiting protects single-instance pilot deployments; multi-instance horizontal scaling in later phases should migrate rate-limit buckets to a shared store (e.g., Redis or PostgreSQL).
