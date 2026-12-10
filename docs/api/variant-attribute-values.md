# Variant attribute values

GET `/api/v1/variant-attribute-values/list?itemId={itemId}&variantId={variantId}`
returns only variant-level values. PUT
`/api/v1/variant-attribute-values/set/{itemId}/{variantId}/{attributeId}` and
DELETE `/api/v1/variant-attribute-values/clear/{itemId}/{variantId}/{attributeId}`
use the same typed discriminator, exact numeric rules, audit and multi-select
semantics as item values. Configurations must
have VARIANT scope; item-level values remain separate. Null in a single
PUT is invalid; DELETE or an empty MULTI_SELECT clears an optional value.
New options must belong to an active company definition and be active;
historical retained inactive definitions/options are readable and safely
removable.

PUT `/api/v1/variant-attribute-values/batch-update/{itemId}/{variantId}`
is an atomic batch of partial updates:
```json
{"values":[
  {"attributeId":"00000000-0000-0000-0000-000000000011","value":{"type":"TEXT","value":"large"}},
  {"attributeId":"00000000-0000-0000-0000-000000000012","value":null}
]}
```
The value property must be present; explicit null clears that value.
Unlisted attributes stay unchanged. At most 1000 distinct attribute IDs.
The response is the full final variant value list.

An existing axis can never be cleared, even in DRAFT. Axis modifications
are allowed only in DRAFT, never after activation/inactivation. Validate
all entries and selection ownership before mutation, compute the canonical
combination key once from the final complete axis state, and write the
variant identity and all value deltas in one transaction. This avoids an
intermediate duplicate when multiple axes change. A duplicate final
identity rolls back the entire batch. Non-axis changes leave the hash and
variant-row audit unchanged; scalar and selected-option audit changes
only on effective value changes. Required descriptive values may be
incomplete in DRAFT; ACTIVE variants cannot clear required values.
Archived parent items and variants reject mutations.

All changes lock the attribute catalog, parent item, then variant. Multi-
select values use individual audited rows, retaining creation audit of
unchanged options. Scalar/multi coexistence is rejected. An effective
mutation emits one variant.attribute-values-changed event with itemId
and typed before/after changes; no-op batches/sets emit nothing.
