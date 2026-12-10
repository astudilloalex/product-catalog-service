# Typed item attribute values

GET `/api/v1/item-attribute-values/list?itemId={itemId}` returns only
configured item-level stored values, ordered by attribute ID.
PUT `/api/v1/item-attribute-values/set/{itemId}/{attributeId}` sets an
explicitly discriminated value:

```json
{"type":"DECIMAL","value":123.45678901}
```

TEXT accepts nonblank strings; INTEGER accepts signed 64-bit integer JSON
numbers (not fractional/string numbers); DECIMAL accepts exact numeric
values representable as DECIMAL(24,8), without rounding or overflow;
BOOLEAN accepts only true/false; DATE accepts ISO YYYY-MM-DD; SINGLE_SELECT
accepts a canonical option UUID and MULTI_SELECT a list of distinct option
UUIDs (up to 1000). Zero and false are real values. A scalar null is invalid;
DELETE `/api/v1/item-attribute-values/clear/{itemId}/{attributeId}`
clears an optional value. An empty MULTI_SELECT list also clears and
returns data=null. Duplicate input options are rejected.

Scalar and single-select values occupy exactly one typed column in
catalog_item_attribute_values, with application creation/update audit.
Multi-select uses one row per option in catalog_item_attribute_selected_options;
there is no scalar row or CSV/JSON persistence. Retained option rows keep
their creation audit; only additions/removals are written. Reads expose a
typed value payload and either scalar audit or each selection's creation
audit. An inconsistent coexistence of scalar and selection rows is rejected.

The definition and configuration must match the company/attribute, type and
ITEM scope. New option assignments require an active option within the same
definition and company; retained inactive selections remain readable and
removable. Inactive definitions cannot acquire new values, but reads, no-ops
and safe clears/removals remain possible. An ACTIVE item cannot clear a
required value; DRAFT may be incomplete. ARCHIVED items cannot mutate values.

Mutations acquire the attribute catalog lock then parent item row lock,
validate all new selections before writing, and persist changes through one
reactive transaction. Effective changes emit item.attribute-values-changed
with typed before/after data and actor context. No-op sets/clears preserve
audit and emit no event. The pure value and validation model is shared with
variant attributes.
