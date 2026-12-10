# Engineering standards

- Use English source code, API contracts, tests, logs, and documentation.
- Depend inward: domain is pure Java; application owns ports and use cases; API and infrastructure implement outer boundaries. Do not annotate domain objects with JPA or Quarkus annotations. Keep Panache entities separate.
- Use Mutiny Uni/Multi and Hibernate Reactive Panache; never block event loops or use JDBC in business paths. JDBC is reserved for Flyway and isolated test provisioning.
- Follow TDD: failing tests first, minimal implementation, refactoring. Cover positive, boundary, failure, company isolation and relevant concurrency behavior. Keep tests deterministic.
- Target methods of 25 lines or fewer, cyclomatic complexity of 5 or fewer, and at most four parameters; use command/value objects.
- Run database-free unit and architecture tests plus compilation/build. Keep PostgreSQL 19 and RabbitMQ integration checks separate and opt-in; never substitute H2 or claim unexecuted tests passed.
- Externalize credentials. Never make automatic schema changes; Flyway owns migrations. Management routes remain independent of business request headers.
- Use `Company-Id` (no `X-` prefix) for the selected-company request header. It identifies a selection, not proof of authorization; the trusted company scope is validated by the shared API contract (PC-03).
- This service is private behind a trusted BFF; no Keycloak/OIDC implementation. No tenants, pricing, tax, billing, inventory, warehouses, suppliers, identity, unit master/conversions or audit-history store.
- Treat the [Product Catalog Service DBML](https://dbdiagram.io/d/Product-Catalog-Service-6acda792e308025ea5d73af4) as the database model source of truth; future schema migrations must follow it.

## API conventions

- Use `/api/v1/{resource-name}/{action}[/{resourceId}]` for business endpoints, with English plural resource names in kebab-case and explicit actions (e.g. `GET /api/v1/catalog-items/get/{itemId}`, `PATCH /api/v1/catalog-items/update/{itemId}`).
- Use GET for reads and lists; POST for creation and business commands; PUT for replacement or setting values; PATCH for partial updates; DELETE for removal or clearing values.
- Put existing record UUIDs in the path after the action; include all resource identifiers when a composite identity is required. Omit the target UUID for create/list operations. Use query parameters for filters and pagination, and do not repeat path identifiers in request bodies.
- Resolve company context exclusively from trusted BFF headers: `Company-Id`, `Authorized-Company-Ids` (comma-separated authorized UUIDs), `User-Id`, and `Process-Id`. Never accept company context through URL paths, query parameters or request bodies.
- Require `Company-Id` for single-company operations and validate that it belongs to `Authorized-Company-Ids`. For explicitly supported multi-company queries, omit `Company-Id` to use the authorized header scope; a supplied selection restricts the query to that company. Never broaden the authorized scope.
- The BFF must strip client-supplied context headers and replace them with verified values. Keep the OpenAPI contract and tests aligned with every business endpoint and its company scope.
