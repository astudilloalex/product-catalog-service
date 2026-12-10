# Variant barcodes

POST/GET/list/PATCH and POST activate/deactivate under
/v1/companies/{companyId}/catalog-items/{itemId}/variants/{variantId}/barcodes
manage company-scoped barcode identities without scanning or inventory
operations. A barcode is active when registered and has its own UUIDv7
and application audit. GTIN and INTERNAL are the supported types.

GTIN inputs are trimmed ASCII numeric strings of length 8, 12, 13 or 14,
with a valid GS1 mod-10 check digit (alternating weights 3 and 1, from
right excluding check digit). Storage and responses use exactly 14 digits
by padding with leading zeros. Original input length is not retained;
equivalent zero-padded GTINs conflict. INTERNAL inputs are trimmed,
case-sensitive, nonblank strings of at most 100 characters without control
characters. They are not automatically converted to GTINs. The company
barcode uniqueness constraint applies across both types and active states.

Barcode and type are immutable. PATCH accepts only isActive; omission is
a no-op. Explicit activate/deactivate commands are idempotent. No master
barcode is deleted; deactivation retains its identity and uniqueness.
Archived parent/variant mutations are rejected, and every nested read or
write verifies item/variant/company membership. List supports isActive
and barcodeType filters, ordered by barcode then ID.

GET /v1/companies/{companyId}/variants accepts exactly one of sku or
barcode. For barcode, optional barcodeType=GTIN or INTERNAL restricts
normalization and type. Without it, consider the exact INTERNAL candidate
and, if checksum/length are valid, the padded GTIN candidate. If more than
one matching record exists return 409 AMBIGUOUS_BARCODE, never choose one
silently. Invalid GTIN with explicit GTIN type returns 400. By default
inactive barcode records are excluded; includeInactive=true permits
historical lookup. Variant lifecycle/effective availability is returned
separately, including historical variant status. No barcode filter applies
to SKU lookup. Effective creation/status changes emit the corresponding
barcode event with item/variant IDs and before/after state atomically.
