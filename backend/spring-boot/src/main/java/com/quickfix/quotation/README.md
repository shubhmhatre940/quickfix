# `quotation` Module

## Responsibility

Manages versioned, itemised quotations submitted by technicians (labour, visiting fee, materials, permitted extra charges), customer approval/revision workflows, and immutable locking of the quote and commission policy snapshot upon customer approval.

## Owned Data

- `quotes`
- `quote_items`

## Boundaries

- All amounts are stored in integer paise.
- Any post-approval modification requires creating a new quote version and obtaining fresh customer approval.

## Planned Phase

Phase 6 (Quote and job lifecycle).
