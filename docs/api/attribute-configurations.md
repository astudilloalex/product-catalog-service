# Item attribute configuration

GET `/api/v1/item-attribute-configurations/list?itemId={itemId}` returns
ordered configurations (sortOrder then attributeId) with scope,
isRequired, isVariantAxis and application audit. Use PUT
`/api/v1/item-attribute-configurations/set/{itemId}/{attributeId}` to upsert,
PATCH `/api/v1/item-attribute-configurations/update/{itemId}/{attributeId}`
for partial changes, and DELETE
`/api/v1/item-attribute-configurations/remove/{itemId}/{attributeId}`
for idempotent safe removal. A configuration
is uniquely identified by company+item+attribute. Defaults for PUT:
isRequired=false, isVariantAxis=false, sortOrder=0. PATCH cannot null out
required configuration properties.

A variant axis must be required and have VARIANT scope. MULTI_SELECT
definitions cannot be axes; all other supported typed attributes can.
New or effectively modified configs require an active company definition.
Existing inactive configs remain readable and an identical retry is a
no-op. Archived items reject mutations.

Every mutation acquires the attribute catalog lock (namespace 42107), then
the parent item row lock. Later variant/value/lifecycle mutations must
follow this order before locking children. Scope/axis changes are rejected
when any associated scalar or selected-option value exists. Axis membership
cannot change once any variant exists; create a new item identity instead
of silently recomputing existing combinations. A new required item
configuration must already have a value on an ACTIVE item; a new required
variant configuration must be satisfied by every active variant. Deletion
requires no values, no existing variant identity using the axis, and no
active-state required configuration. No implicit cascade or value migration.

Only effective changes update audit and emit item.attribute-configuration-changed
with attributeId and before/after snapshots. Deletion has after=null.
No new table or schema modification is introduced.
