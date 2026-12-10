# External media references

POST `/api/v1/item-media/create` (required itemId in JSON), GET
`/api/v1/item-media/list?itemId={itemId}`,
`/api/v1/item-media/get/{itemId}/{mediaId}`, PATCH
`/api/v1/item-media/update/{itemId}/{mediaId}` and DELETE
`/api/v1/item-media/delete/{itemId}/{mediaId}` manage local reference
records only. Each record has UUIDv7, company/item ownership, optional immutable variantId,
mediaReference, optional altText and sortOrder, with application audit.
A null/omitted variantId represents general item media. A non-null variant
must belong to the same item and company.

mediaReference is an opaque nonblank string, trimmed to at most 2048
characters without control characters. It is never executed, fetched,
parsed as a storage credential or dereferenced. Alt text is optional,
at most 255 characters; sortOrder is nonnegative, default 0. PATCH
changes only reference/altText/order; explicit null clears altText.
Association IDs cannot be patched (remove/create a new record instead).
No upload, signed URL, download, remote storage or deletion is performed.

List is paginated with stable sortOrder, ID ordering. Optional variantId
filter selects only refs specific to that matching variant. GET item
detail includes up to ten general reference previews; GET variant detail
includes up to ten general and matching variant previews, ordered the
same way. Lists and mutation responses omit the preview; the dedicated
media list provides all references.

PUT `/api/v1/item-media/reorder/{itemId}` with {"mediaIds":[...]} specifies the complete current
item media ID set in desired order (up to 1000 distinct IDs); positions
are assigned zero-based sortOrder. Missing/foreign/duplicate IDs or an
oversized current set reject atomically. Only changed sort orders update
audit. Reordering locks item then changed associated variants in stable
ID order. All create/update/delete operations also lock the parent and
any associated variant; archived parents or edited archived variants
reject modifications. Repeat DELETE of a missing reference is a no-op
when the item exists and is mutable. Reads remain historical.

Effective creates/updates/deletes emit media.created/updated/removed
with before/after reference state, and effective reorder emits one
item.media-reordered with before/after IDs and sort orders. Local
deletion never removes the referenced external object. No-op operations
preserve audit and emit no event.
