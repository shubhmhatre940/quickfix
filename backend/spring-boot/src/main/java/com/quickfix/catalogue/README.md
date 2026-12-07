# `catalogue` Module

## Responsibility

Manages the admin-controlled dynamic service catalogue: categories, services, sub-services, issue types, display ordering, translations, skill requirements, and service areas.

## Owned Data

- `service_categories`
- `services`
- `service_areas`

## Boundaries

- Services referenced by historical bookings must never be hard-deleted; deactivate instead.
- Publishes catalogue-change events to invalidate chatbot menu caches.

## Planned Phase

Phase 2 (Dynamic admin configuration).
