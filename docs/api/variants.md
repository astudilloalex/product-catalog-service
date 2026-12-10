# Catalog variants and presentation identity

POST `/api/v1/variants/create` creates an explicit DRAFT variant for any item
type. Required JSON fields: itemId, SKU (trimmed, case-sensitive,
company-unique) and unitOfMeasureCode. Optional name,
contentQuantity and contentUnitOfMeasureCode; the last two must both be
present or absent. Content quantity must be positive and exactly representable
as DECIMAL(24,8). Both unit codes are validated through the measurement
reference port, before the transaction. No unit conversion or price/stock is
performed.

axisValues is a list of {"attributeId":"uuid","value":{"type":"...","value":...}}
entries containing exactly the configured variant axes. Empty/omitted is
valid for a standard item without axes. All configured axes must be supplied
with the correct scalar or single-select type and active definition/options.
Other descriptive attributes may be incomplete until activation. The
variant and its typed axis rows commit together. No implicit default
variant or unknown measurement reference is generated.

GET `/api/v1/variants/get/{itemId}/{variantId}` and PATCH
`/api/v1/variants/update/{itemId}/{variantId}` are company/item scoped.
GET `/api/v1/variants/list?itemId={itemId}` filters SKU and status and
orders by SKU then ID. GET `/api/v1/variants/lookup?sku=...` looks up one
variant by its company-scoped SKU. Every view includes the
distinct brandIds inherited from the master item; variants have no separate
brand assignment. PATCH permits optional name changes, and SKU/presentation
identity changes only while DRAFT. Explicit null clears name or both content
properties together; omission retains fields. Archived parent/variant
mutations are rejected. No lifecycle transitions are included here.

## Combination key (internal, version PCV1)

SHA-256 of a sequence of UTF-8 strings, each prefixed by its four-byte
big-endian byte length. The sequence is: PCV1, commercial unit code,
content-presence marker ("0" absent, "1" present), optional normalized
plain-string quantity and content unit code, axis count as decimal text,
then each axis sorted lexicographically by stable UUID string: attribute
UUID, exact type enum, canonical value. Decimal values use
stripTrailingZeros().toPlainString(), integers use signed decimal text,
booleans true/false, dates YYYY-MM-DD, UUIDs canonical lowercase, and text
its exact value. No mutable labels, SKU or names enter the hash. Equivalent
decimal representations have the same identity; different reference unit
codes remain distinct. The hash is not exposed as a writable or response
field. The approved unique company+item+combination key constraint rejects
duplicate identities even with different SKUs.

Mutations acquire the attribute catalog lock then item and variant locks.
Presentation changes revalidate the required unit codes outside the write
transaction and recheck current identity before saving, then recompute the
hash using stored axis values in the same transaction. Creation and effective
updates emit variant.created/updated events containing itemId and typed axis
data where relevant. No-op updates do not touch audit or outbox. Future
variant attribute mutations reuse the axis service and combination algorithm.
