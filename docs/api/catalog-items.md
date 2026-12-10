# Catalog items

Use the shared trusted-company headers for every route, including the
selected `Company-Id`.

- POST `/api/v1/catalog-items/create`
- GET `/api/v1/catalog-items/list`
- GET `/api/v1/catalog-items/get/{itemId}`
- PATCH `/api/v1/catalog-items/update/{itemId}`

See [lifecycle](lifecycle.md) for explicit activation/deactivation/archive.

Create accepts code, name, optional description, and itemType
(PHYSICAL_PRODUCT, DIGITAL_PRODUCT, SERVICE). New items are DRAFT and their
IDs come from PostgreSQL UUIDv7. Code is trimmed and case-sensitive, name is
trimmed, and audit timestamps/actors are set by the application. Duplicate
company-scoped codes return 409 DATA_CONFLICT.

PATCH accepts only code, name and description. Omission keeps the existing
value; explicit null clears description only. Item type and lifecycle status
are not PATCH fields. Code changes are allowed only in DRAFT. Archived items
reject effective modifications. No-op PATCH returns the current item without
changing audit or writing an outbox event.

List filters: code (exact normalized), name (case-insensitive literal
substring), itemType and status. Stable order: name ascending, ID ascending.
Pagination is zero-based with limit 1–100. Neither reads nor writes can
access items belonging to another company.

All effective creates and updates call the transactional outbox port with
`catalog.item.created.v1` or `catalog.item.updated.v1`, including an after
snapshot or before/after snapshots. A pessimistic row lock serializes
descriptive updates, so concurrent disjoint PATCH operations can preserve
both changes. No physical deletion, lifecycle activation, pricing or stock
is introduced.
