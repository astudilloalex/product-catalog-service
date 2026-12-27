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

## Measurement Reference integration

Set `MEASUREMENT_BASE_URL` to the service origin without an API path
(default `http://localhost:8091`). The connection and read timeouts are
`MEASUREMENT_CONNECT_TIMEOUT_MS` (1000) and `MEASUREMENT_READ_TIMEOUT_MS` (2000).

Catalog calls `GET /api/v1/measurement-units/resolve?system=CORE&code=KG`
once per distinct unit code before the write transaction. It forwards the
trusted `Process-Id` and `User-Id` only. Units are global. For these lookups
the actor must contain at most 128 Unicode code points and no commas.
An incompatible actor returns 400 `INVALID_USER_ID` before the call.

| Catalog operation under `/api/v1` | When Catalog resolves units |
| --- | --- |
| `POST /attribute-definitions/create` | An INTEGER or DECIMAL definition includes a unit. |
| `PATCH /attribute-definitions/update/{attributeId}` | The unit changes to a non-null code. |
| `POST /variants/create` | Resolve the commercial unit and any content unit. |
| `PATCH /variants/update/{itemId}/{variantId}` | The presentation changes, including a change to content quantity. |
| `POST /variants/activate/{itemId}/{variantId}` | The variant transitions to active. |
| `POST /catalog-items/activate/{itemId}` | The item transitions to active. Resolve units across its active variants. |

Codes are trimmed, case-sensitive CORE identifiers matching
`[A-Za-z0-9_][A-Za-z0-9_.-]{0,15}`. A successful 200
`MEASUREMENT_UNIT_RESOLVED` must echo the process ID and the requested
`data.identifier`. Catalog requires `data.active` and uses `data.quantityKind`
as the dimension. It preserves a valid alias such as `KG` even when
`preferredCoreCode` is `KGM`. Conversion availability is irrelevant to
unit validation. Use consistent codes when defining variant combinations.

| Provider result | Catalog response |
| --- | --- |
| Correlated 404 `UNKNOWN_UNIT` | 400 `UNKNOWN_UNIT` |
| Resolved unit with `active=false` | 400 `INACTIVE_UNIT` |
| Wrong route, invalid envelope, mismatched identifier or process ID | 502 `INVALID_MEASUREMENT_RESPONSE` |
| Timeout, connection failure or 5xx | 503 `MEASUREMENT_UNAVAILABLE` |

Reads, descriptive edits, startup and health checks require no lookup.
Dev mode uses a local fixture matching the published CORE identifiers,
including `GRM`, `LTR`, `MLT` and `MTR` for gram, litre, millilitre and metre.
Production always calls Measurement Reference when validation is required.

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
