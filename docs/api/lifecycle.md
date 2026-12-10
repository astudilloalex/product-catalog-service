# Catalog lifecycle

Use POST `/api/v1/catalog-items/{activate|deactivate|archive}/{itemId}`
and `/api/v1/variants/{activate|deactivate|archive}/{itemId}/{variantId}`.
The transition matrix is the same for items and variants:

| Current | Allowed effective transitions |
| --- | --- |
| DRAFT | ACTIVE, ARCHIVED |
| ACTIVE | INACTIVE, ARCHIVED |
| INACTIVE | ACTIVE, ARCHIVED |
| ARCHIVED | none |

Same-state retries return the existing state with unchanged audit and no
event. There is no transition to DRAFT. Item type and used variant
SKU/presentation/axis identity remain immutable. Archive is terminal and
retains all historical rows.

A variant may activate under a DRAFT or INACTIVE parent for staging, but
its effectiveAvailable response flag is true only when both parent and
variant are ACTIVE. Variant activation requires all configured required
VARIANT values and complete valid axes/combination identity. Item activation
requires all configured required ITEM values and at least one ACTIVE
variant, with every active variant passing the same value and identity
checks. Historical inactive definitions/options remain valid stored
references; new assignments to them remain forbidden. No price, inventory,
tax or downstream readiness checks are performed.

Activation revalidates commercial/content units via the measurement port
before the write transaction. The current unit set and all required value/
identity invariants are rechecked inside the transaction. Concurrent changes
requiring unvalidated units return 409 ACTIVATION_CHANGED_RETRY. The attribute
catalog lock is taken first, then item row, then affected variants in stable
ID order. All config/value/identity mutation slices share the same order and
prevent clearing required active values or changing established identity.
A live item cannot lose its last ACTIVE variant by deactivate or archive.

Parent deactivate leaves child statuses unchanged; parent archive freezes all
descendant mutations, preserving their statuses for historical reads.
Effective availability is false under either inactive or archived parents.
Effective item/variant state changes update audit and emit the corresponding
status-changed event with before/after statuses in the same transaction.
