# Company brands and item associations

Company-scoped brand master records are created through POST
`/api/v1/brands/create`, with code, name, optional description,
opaque logoReference and optional websiteUrl. Code is trimmed and
case-sensitive. The database enforces company-specific normalized name
uniqueness using lower(trim(name)); different companies may share names.
The URL must be an absolute HTTP(S) URI without embedded credentials and
at most 500 characters; it is never fetched. Logos are opaque references,
not uploads. Use GET `/api/v1/brands/get/{brandId}` and
`/api/v1/brands/list`, PATCH `/api/v1/brands/update/{brandId}`, and
POST `/api/v1/brands/activate/{brandId}` or
`/api/v1/brands/deactivate/{brandId}`. Explicit null clears optional descriptive fields.
List filters: exact code, case-insensitive name substring, isActive,
ordered by name then ID.

GET `/api/v1/item-brands/list?itemId={itemId}`, PUT
`/api/v1/item-brands/replace/{itemId}` (body {"brandIds": [...]}), PUT
`/api/v1/item-brands/add/{itemId}/{brandId}` and DELETE
`/api/v1/item-brands/remove/{itemId}/{brandId}` support an audited set
of 0–1000 brand IDs. New links must reference active company brands;
existing inactive links remain readable, removable and may be retained in
a replacement. Archived items cannot mutate links. Replacement validates
all new links before changing anything. No-op writes retain creation audit
and emit no event. A company advisory lock (namespace 42106) serializes
brand activity and link changes before the item row lock.

Items can have zero or many brands. Variants inherit the item association
set when the variant slice is implemented; there is no variant-brand table.
GET `/api/v1/catalog-items/list` supports brandId as a company-scoped filter using an
indexed association subquery; the reverse repository port returns distinct
item IDs for a bounded brand set for later search. Compatibility belongs to
dynamic attributes, not actual product brand links.

Effective brand mutations emit brand.created/updated/status-changed;
item association mutations emit item.brands-changed with before/after and
added/removed IDs through the atomic outbox hook.
