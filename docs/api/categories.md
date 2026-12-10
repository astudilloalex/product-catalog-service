# Category hierarchy and item classification

Use shared trusted-company headers. Categories are company-scoped master
records; no physical deletion. POST /v1/companies/{companyId}/categories
creates an active root or child (optional parentId), with trimmed
case-sensitive code, name, optional description and nonnegative sortOrder
(default 0). GET lists with optional code, parentId, rootsOnly, isActive and bounded
pagination, ordered by sortOrder, code, ID. GET/PATCH /{categoryId} reads or
changes descriptive fields and optional parent. Omitted values stay unchanged;
explicit null clears description or parent (moves to root). POST /{categoryId}/activate
and /deactivate change active state idempotently and preserve relationships.

GET /{categoryId}/tree returns preorder descendants, including the root,
relative depth and ancestry ID path, with siblings ordered by sortOrder,
code, ID. Depth is limited to 64 edges and subtree traversal to 1000 nodes;
exceeding bounds returns conflict without silently truncating. Reparenting
checks ancestors and moved subtree depth, and rejects self/indirect cycles.
Every hierarchy mutation obtains a transaction-scoped advisory lock using
a stable hash of the company ID and namespace seed 42105. This serializes
concurrent reparents and activity changes. A new parent must exist, be active
and belong to the company. Inactivation does not cascade; children retain
independent active states and remain visible, including in tree ancestry.

Item categories are an audited set at
/v1/companies/{companyId}/catalog-items/{itemId}/categories. GET returns
category IDs and creation audit, including inactive linked categories.
PUT /{categoryId} adds, DELETE /{categoryId} removes, and PUT collection
with {"categoryIds": [...]} replaces the full set atomically (0–1000 IDs,
no duplicates). Existing inactive links may be retained/removed; new links
to inactive or inaccessible categories are rejected. Validate all additions
before changes. Repeated add/remove/replace is a no-op; an archived item
rejects association mutations. Mutations lock the hierarchy first and the
item row second; this prevents races with deactivation and concurrent item
updates. No-op operations leave creation audit and events untouched.

Effective category create, update and status changes emit category events;
effective association changes emit item.categories-changed with sorted
before/after/added/removed IDs. All are persisted atomically with the mutation.
