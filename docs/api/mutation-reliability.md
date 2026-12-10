# Reliable mutations and audit

Creation is protected by company-scoped natural keys: item/category/brand/
attribute code, variant SKU, option code under its definition, and barcode
(PC-16). A repeated POST returns 409 DATA_CONFLICT rather than creating a
second record. Retrieve the existing record by its natural-key list filter
(or company SKU/barcode lookup); no durable original-response
Idempotency-Key replay is promised. Outbox events are not a replay store.
No Redis, distributed lock service, idempotency table or audit-history
table is introduced.

PUT set/association/value operations describe the desired final state.
PATCH changes only supplied fields; a normalized no-op preserves audit
and events. Repeated deletion of an absent association or optional value
succeeds when its parent and configuration still exist. Missing or
inaccessible parents are 404; archived guards and active invariants apply
to every mutation. Same-state lifecycle retries do not call a provider or
write an event. A conflict caused by a natural-key or identity race is
resolved by reading current state and making an explicit new request.

## Transactions and bounded failures

All business reads and writes use a reactive transaction port. Each
transaction applies PostgreSQL transaction-local settings and a bounded
Uni operation deadline, so configuration cannot leak to another pooled
connection:

| Environment | Default | Purpose |
| --- | --- | --- |
| DB_LOCK_TIMEOUT | 2s | Lock/advisory-lock acquisition |
| DB_STATEMENT_TIMEOUT | 10s | Individual SQL statement |
| DB_OPERATION_TIMEOUT | 30s | Transaction and caller operation deadline |

Positive timeouts must be ordered lock <= statement <= operation and the
operation must not exceed five minutes. SQLSTATE 23505/23503 maps to
409 DATA_CONFLICT, check/input constraints to 400 INVALID_DATA, lock/
statement/transaction timeout to 503 DATABASE_TIMEOUT, connection and
server unavailability to 503 DATABASE_UNAVAILABLE, and serialization/
deadlock to 503 DATABASE_RETRYABLE. Unexpected failures are sanitized 500.
No SQL string, constraint detail or exception text is returned. No
automatic retry of database operations is performed, especially after a
connection loss or an ambiguous commit result. Read current state before
deciding whether to retry a mutation.

Company-scoped hierarchy/brand/attribute advisory locks use distinct
namespaces. For attributes/lifecycle/variant operations, acquire attribute
catalog lock, then item row, then variant/config/value children. Category
or brand association writes acquire their own catalog lock then item row.
All child writers use the parent item lock, and multi-row operations
commit/roll back atomically with outbox. Unique constraints remain the
final concurrency authority. Never issue parallel operations in one
Hibernate session or hold locks across HTTP/broker calls.

## Audit and historical events

All mutable rows use the same application Clock and trusted nonblank
actor (up to 255 characters; UUID, numeric or opaque string). Audit is
normalized to PostgreSQL microsecond precision. Creation sets both
timestamps/actors together; only an effective modification changes
updated fields. The four immutable association tables (item category,
item brand, item selected option, variant selected option) have creation
audit only. Retained association rows are not rewritten. No-op comparisons
happen before persistence.

The event ID, company/aggregate ID/type and versioned eventType carry entity
identity and operation; headers contain actorId and processId; payload
contains meaningful before/after or link/value deltas, including removed
keys. Events are atomic with business writes in stored-only/published
modes; disabled mode deliberately stores no historical capture. The
outbox is not a separate audit-history implementation. Later barcode/media
slices follow the same contract.
