# `identity` Module

## Responsibility

Owns user accounts, authentication flows, admin MFA, RBAC authorisation policies, and portal/dashboard session management.

## Owned Data

- `users`
- `customers`
- `technician_credentials`

## Boundaries

- Exposes authentication and principal/role lookup interfaces to other modules.
- Enforces separate authentication boundaries for the technician portal and admin dashboard.
- Never stores plaintext passwords (Argon2id or BCrypt only) and never logs credentials or full phone numbers.

## Planned Phase

Phase 1 (Repository and security foundation).
