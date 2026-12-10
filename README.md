# Product Catalog Service

Manage the master catalog of goods and services belonging to a company, including their identification, classification, descriptive attributes, variants and lifecycle.

## Quickstart

Requirements: Java 25 and Docker for infrastructure checks. The checked-in Gradle 9.7.0 wrapper uses a verified distribution checksum. Quarkus 3.40.2 is pinned in the plugin and enforced platform BOM.

```sh
./gradlew test build
./gradlew quarkusDev
```

The default test and build tasks require no PostgreSQL or RabbitMQ. Dev mode starts an isolated PostgreSQL 19 Dev Service when no database URL is supplied. Management endpoints are on port 9000: `/q/health` and `/q/metrics`. OpenAPI is served on the application port (8080) at `/q/openapi`. No business endpoints are implemented yet.

### Integration tests

```sh
./gradlew integrationTest
```

This explicitly starts isolated PostgreSQL 19 and RabbitMQ containers, runs Quarkus with the integration profile, verifies reactive database access and the Flyway history boundary, and checks the broker connection. Docker must be running; no production databases or brokers are used.

### Production / packaged application

Provide these environment variables through your deployment's secret/configuration system:

| Variable | Purpose |
| --- | --- |
| DB_REACTIVE_URL | Reactive PostgreSQL URL, e.g. `postgresql://db:5432/catalog` |
| DB_JDBC_URL | JDBC URL, e.g. `jdbc:postgresql://db:5432/catalog`, for Flyway |
| DB_USERNAME | Database username |
| DB_PASSWORD | Runtime database password |
| DB_MIGRATION_USERNAME | Flyway migration role |
| DB_MIGRATION_PASSWORD | Flyway migration password |
| RABBITMQ_HOST / RABBITMQ_PORT | Broker endpoint, when messaging is enabled |
| RABBITMQ_USERNAME / RABBITMQ_PASSWORD | Broker credentials, when messaging is enabled |

```sh
./gradlew build
java -jar build/quarkus-app/quarkus-run.jar
# Optional JVM container image:
docker build -f src/main/docker/Dockerfile.jvm -t product-catalog-service:jvm .
```

Flyway owns schema migrations; Hibernate does not generate a schema. There are no broker channels yet, so startup does not require broker connectivity. The service is private behind a trusted BFF; the bootstrap request context reads the selected company from `Company-Id` (a canonical UUID), without an `X-` prefix. Management endpoints do not require that header.

`Company-Id` identifies the selected company, not an authorization grant. The shared API contract and trusted company-scope validation are defined in [PC-03](https://github.com/astudilloalex/product-catalog-service/issues/3).

### Native container build

```sh
./gradlew build -Dquarkus.native.enabled=true
docker build -f src/main/docker/Dockerfile.native -t product-catalog-service:native .
```

The native build uses a Java 25 Mandrel builder container. Native compilation is optional for local development.

## Data model

The [Product Catalog Service DBML](https://dbdiagram.io/d/Product-Catalog-Service-6acda792e308025ea5d73af4) is the source of truth for the database model. The approved baseline contains 16 application tables and the technical Flyway history table. See [DBML](docs/database/product-catalog.dbml) and [V1 SQL](src/main/resources/db/migration/V1__create_product_catalog_schema.sql). V1 supersedes the empty bootstrap placeholder before deployment; never modify an applied V1. Use the [role bootstrap artifact](docs/database/bootstrap-roles.sql) only when provisioning a dedicated database. Hibernate validates mappings but never creates or updates the schema. Runtime and migration URLs must target the same database. Database-generated IDs use UUIDv7; application audit timestamps and actor identifiers are mandatory.

## Architecture

- `domain`: pure Java models and rules.
- `application`: use cases and inward-facing ports, including clock and request context.
- `api`: REST boundary, DTOs, errors and header adapter.
- `infrastructure`: reactive Panache entities/repositories, transaction adapters, clients and configuration.

ArchUnit guards inward dependencies and separates persistence models from the domain. No tenant, inventory, pricing or identity functionality is introduced in this bootstrap.
