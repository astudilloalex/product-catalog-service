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
