# Shared API contract

All business endpoints use `/api/v1/{resource-name}/{action}[/{resourceId}]`.
Resource names are plural, English and kebab-case. Collection create/list
routes omit the target UUID; existing records use resource UUIDs after the
action (all required parent/child IDs for a composite identity). For example:

| Method | Path |
| --- | --- |
| POST | `/api/v1/catalog-items/create` |
| GET | `/api/v1/catalog-items/list?page=0&limit=20` |
| GET | `/api/v1/catalog-items/get/{itemId}` |
| PATCH | `/api/v1/catalog-items/update/{itemId}` |
| POST | `/api/v1/catalog-items/activate/{itemId}` |

Place filters, pagination and parent IDs for collection reads in query
parameters. Child creation carries required parent IDs in JSON; never
repeat path IDs in a body. Company context is exclusively header-based.
No compatibility routes are provided for the former company-prefixed URLs.

Success: `{status,code,data}`. Error: `{status,code}`. HTTP status matches
the envelope status. Codes are stable English identifiers; internal SQL and
exception details are never returned.

## Trusted ingress

This is a private service. Restrict network access to the trusted BFF using
private ingress/service authentication. The BFF MUST strip all incoming
internal context headers, resolve tenant to companies and verify company
existence and actor access in Company Registry using its proper tenant context,
then set the following headers on the private request. Catalog does not know
tenant IDs and does not call Company Registry.

- `Authorized-Company-Ids`: one header with 1–100 distinct, comma-separated,
  canonical lowercase UUIDs, no whitespace, wildcard or duplicate IDs.
- `Company-Id`: selected company, canonical lowercase UUID. Required for
  single-company operations; optional only on POST
  `/api/v1/catalog-items/search` and `/api/v1/catalog-items/group`. It must
  belong to `Authorized-Company-Ids`; it is not proof of authorization.
  `X-Company-Id` is not a substitute.
- `User-Id`: one nonblank actor identifier of at most 255 characters; may be
  a UUID, numeric identifier or opaque string, without control characters.
  Supply a non-PII identifier rather than a name or email address.
- `Process-Id`: exactly one canonical lowercase UUID; echoed on responses
  and propagated in reactive logging context.

Missing or malformed context returns 400 (missing selection:
`MISSING_COMPANY_ID`); a selected company outside trusted scope returns the
same 404 as absent resources. Company IDs are not accepted from paths, query
parameters or JSON request bodies. An explicitly supported multi-company
query uses the authorized header scope when no company is selected; a
selected company narrows that query to one company. The BFF may narrow the
verified authorized header scope before forwarding a request. Every query
remains company-scoped and the company-access port checks each searched
company. Management endpoints remain independent of business headers.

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
