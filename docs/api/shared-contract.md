# Shared API contract

All business endpoints are under `/v1`; single-company endpoints use
`/v1/companies/{companyId}/...`. Success: `{status,code,data}`. Error:
`{status,code}`. HTTP status matches the envelope status. Codes are stable
English identifiers; internal SQL and exception details are never returned.

## Trusted ingress

This is a private service. Restrict network access to the trusted BFF using
private ingress/service authentication. The BFF MUST strip all incoming
internal context headers, resolve tenant to companies and verify company
existence and actor access in Company Registry using its proper tenant context,
then set the following headers on the private request. Catalog does not know
tenant IDs and does not call Company Registry.

- `Authorized-Company-Ids`: one header with 1–100 distinct, comma-separated,
  canonical lowercase UUIDs, no whitespace, wildcard or duplicate IDs.
- `Company-Id`: optional selected company, canonical lowercase UUID. If
  present on a single-company route, it must match the path. The selected
  header is not proof of authorization. `X-Company-Id` is not a substitute.
- `User-Id`: one nonblank actor identifier of at most 255 characters; may be
  a UUID, numeric identifier or opaque string, without control characters.
  Supply a non-PII identifier rather than a name or email address.
- `Process-Id`: exactly one canonical lowercase UUID; echoed on responses
  and propagated in reactive logging context.

Missing or malformed context returns 400. A path or requested company outside
trusted scope, or a selected-company mismatch, returns the same 404 as absent
resources. Cross-company queries must explicitly pass company IDs and call
the company-access port for every requested ID. Management endpoints are
independent of this contract.

## Proposed measurement integration

Configure `MEASUREMENT_BASE_URL`, `MEASUREMENT_CONNECT_TIMEOUT_MS` (default
1000), and `MEASUREMENT_READ_TIMEOUT_MS` (default 2000). This is a proposed
provider contract rather than an assertion that the endpoint currently exists.
The reactive adapter requests GET `/v1/units/{code}` and expects HTTP 200 with
`{"code":"KG","dimension":"MASS","active":true}`. Unknown or inactive units
produce 400; invalid provider data 502; unavailable provider 503. Calls are
made before opening a persistence transaction. Reads use persisted unit codes.
No startup connectivity is required. Dev mode uses an explicit local fixture
(EA, KG, G, L, ML, M, KGM, LBR, LTR, HUR); production has no fixture or silent fallback.

## Mutation and pagination policy

Codes are trimmed and case-sensitive. Natural-key collisions on create are
409; association sets and replacements describe the desired final state and
may be repeated without duplicating associations. No generic durable replay
guarantee for Idempotency-Key is provided. All business SQL writes use the
reactive transaction port; generated IDs come from PostgreSQL UUIDv7 inside
the reactive session. Audit timestamps/actors are supplied by the application.

Pagination is zero-based, limit 1–100 (default 20), with stable sorting and
UUID tie-breakers. Responses expose items, page, limit and total. All business routes
are maintained in the static OpenAPI 3.1 document.
