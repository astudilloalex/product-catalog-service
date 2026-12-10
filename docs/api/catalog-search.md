# Catalog search and grouping

GET `/api/v1/catalog-items/list` (selected Company-Id required) supports exact code, literal
case-insensitive name substring, itemType, status, repeated categoryId and
brandId, categoryMatch/brandMatch (ANY default or ALL), exact variantSku,
barcode with optional barcodeType, available, and repeated attributeFilter
JSON objects. URL-encode each JSON attributeFilter query parameter.

POST `/api/v1/catalog-items/search` accepts an optional filters object with the
same fields (categoryIds, brandIds, attributeFilters are JSON arrays).
Company scope comes only from trusted headers. With Company-Id, search
that selected company within Authorized-Company-Ids. Without Company-Id,
search all companies in the nonempty authorized header scope. No company
selection fields are accepted in the body or query string. Unauthorized
selection returns 404; missing or malformed scope returns 400. Catalog
never resolves tenants.

Example (multi-company search with no selected Company-Id):
```http
POST /api/v1/catalog-items/search
Authorized-Company-Ids: 00000000-0000-0000-0000-000000000001,00000000-0000-0000-0000-000000000002
User-Id: example-actor
Process-Id: 00000000-0000-0000-0000-000000000003
Content-Type: application/json
```

```json
{"page":0,"limit":20,
 "filters":{"brandIds":["00000000-0000-0000-0000-000000000002"],"brandMatch":"ANY",
 "available":true,"attributeFilters":[
   {"attributeId":"00000000-0000-0000-0000-000000000003","scope":"ITEM","operator":"EQ","value":{"type":"TEXT","value":"cotton"}},
   {"attributeId":"00000000-0000-0000-0000-000000000004","scope":"VARIANT","operator":"RANGE","rangeType":"DECIMAL","minimum":0.5,"maximum":2}
 ]}}
```

EQ accepts a scalar or single-select typed value. RANGE accepts INTEGER
or DECIMAL and inclusive minimum and/or maximum (at least one); exact
numeric bounds are validated. ANY/ALL accept a nonempty MULTI_SELECT
option-ID set. All distinct filters combine with AND. Configuration scope
and definition type are enforced in the query; unknown, inaccessible or
nonmatching IDs/types return no matching rows. No cross-company resource
disclosure. All variant predicates, including SKU/barcode/typed attributes,
must match the **same** variant. Barcode search matches active barcode
candidates of the requested type, or either valid candidate when untyped;
the separate exact variant lookup rejects singular ambiguity. Availability
is true only for ACTIVE items having an ACTIVE variant matching the relevant
variant predicates. available=false selects matches without that effective
availability.

Limits: at most 100 distinct company IDs, 50 distinct category or brand IDs
per set, 10 attribute filters, 50 selected options per filter, 512 characters
for an EQ text value, 2048 characters per GET attributeFilter JSON object.
Code/name/SKU/barcode have their documented length bounds. Offset pagination
is zero-based, limit 1–100, maximum offset 10000; stable order by item name,
company ID, item ID. Exact total is counted at query time; there is no
snapshot guarantee across requests/pages.

The summary contains item fields/audit, sorted category and brand IDs,
effectiveAvailable and the first general mediaReference if present.
Dedicated detail/value/variant/media routes provide bounded further data.
SQL uses parameterized correlated EXISTS/count predicates and bounded
projections, not per-result entity loading or N+1 requests.

GET `/api/v1/catalog-items/group?groupBy=BRAND` (or CATEGORY) requires a
selected Company-Id. POST `/api/v1/catalog-items/group` (same header scope as
search, plus filters, paging and groupBy in the JSON body) supports one or
multiple authorized companies. Both return company-scoped groups. Null groupId
means ungrouped; a multi-brand/category item counts in each applicable
group but once in distinctItemTotal. Never merge companies or group by
mutable names. Groups order by company ID then group ID, null first;
totalGroups and distinctItemTotal are separate exact counts. No stock,
price, tax or external text-search engine.
