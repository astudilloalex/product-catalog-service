# Product Catalog Service

Manage the master catalog of goods and services belonging to a company, including their identification, classification, descriptive attributes, variants and lifecycle.

## Quickstart

Requirements: Java 25 and Docker for infrastructure checks. The checked-in Gradle 9.7.0 wrapper uses a verified distribution checksum. Quarkus 3.40.2 is pinned in the plugin and enforced platform BOM.

```sh
./gradlew test build
./gradlew quarkusDev
```

The default test and build tasks require no PostgreSQL or RabbitMQ. Dev mode starts an isolated PostgreSQL 19 Dev Service when no database URL is supplied. Management endpoints are on port 9000: `/q/health` and `/q/metrics`. OpenAPI is served on the application port (8080) at `/q/openapi`. Catalog item endpoints use explicit actions under `/api/v1/catalog-items`; see [catalog item API](docs/api/catalog-items.md).

### Integration tests

```sh
./gradlew integrationTest
```

This explicitly starts isolated PostgreSQL 19 and RabbitMQ containers, runs Quarkus with the integration profile, verifies reactive database access and the Flyway history boundary, checks the broker connection and verifies the complete catalog creation-to-search
contract. Docker must be running; no production databases or brokers are used.

### Production / packaged application

Provide these environment variables through your deployment's secret/configuration system:

| Variable | Purpose |
| --- | --- |
| DB_REACTIVE_URL | Reactive PostgreSQL URL, e.g. `postgresql://postgresql:5432/product_catalog_service` |
| DB_JDBC_URL | JDBC URL, e.g. `jdbc:postgresql://postgresql:5432/product_catalog_service`, for Flyway |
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

Flyway owns schema migrations; Hibernate does not generate a schema. Outbox is disabled by default; see the [outbox delivery modes and contract](docs/events/outbox.md). Only published mode requires broker credentials. The service is private behind a trusted BFF; the request context validates selected company and the trusted authorized-company scope. Management endpoints do not require that header.

`Company-Id` identifies the selected company, not an authorization grant. All company scope is provided by trusted headers; resource UUIDs follow the action in URL paths. See the [shared API contract](docs/api/shared-contract.md) and [OpenAPI](src/main/resources/META-INF/openapi.yaml).

### Native container build

```sh
./gradlew build -Dquarkus.native.enabled=true
docker build -f src/main/docker/Dockerfile.native -t product-catalog-service:native .
```

The native build uses a Java 25 Mandrel builder container. Native compilation is optional for local development.

## Data model

The [Product Catalog Service DBML](https://dbdiagram.io/d/Product-Catalog-Service-6acda792e308025ea5d73af4) is the source of truth for the database model. The approved baseline contains 16 application tables and the technical Flyway history table. See [DBML](docs/database/product-catalog.dbml) and [V1 SQL](src/main/resources/db/migration/V1__create_product_catalog_schema.sql). V1 supersedes the empty bootstrap placeholder before deployment; never modify an applied V1. See [database provisioning](deployment/README.md#one-time-vps-setup) for a dedicated database. Hibernate validates mappings but never creates or updates the schema. Runtime and migration URLs must target the same database. Database-generated IDs use UUIDv7; application audit timestamps and actor identifiers are mandatory.

## Architecture

- `domain`: pure Java models and rules.
- `application`: use cases and inward-facing ports, including clock and request context.
- `api`: REST boundary, DTOs, errors and header adapter.
- `infrastructure`: reactive Panache entities/repositories, transaction adapters, clients and configuration.

ArchUnit guards inward dependencies and separates persistence models from the domain. No tenant, inventory, pricing or identity functionality is included in this service.

## API and operations guide

The private BFF supplies trusted actor and company context; it must strip
client-supplied context headers and verify company authorization first.
See [shared contract and measurement provider](docs/api/shared-contract.md)
for errors, pagination, unit lookup and timeout semantics.

- [Items](docs/api/catalog-items.md), [categories](docs/api/categories.md),
  [brands](docs/api/brands.md), [attribute definitions](docs/api/attribute-definitions.md)
- [Attribute configurations](docs/api/attribute-configurations.md),
  [item values](docs/api/item-attribute-values.md), [variants](docs/api/variants.md),
  [variant values](docs/api/variant-attribute-values.md)
- [Lifecycle](docs/api/lifecycle.md), [barcodes](docs/api/barcodes.md),
  [media](docs/api/media.md), [search and grouping](docs/api/catalog-search.md),
  [mutation reliability](docs/api/mutation-reliability.md)
- [Schema and roles](docs/database/README.md), [event contract](docs/events/outbox.md),
  [JSON event schema](docs/events/event.schema.json),
  [private deployment, configuration, telemetry and rollback](deployment/README.md),
  [complete environment template](deployment/product-catalog.env.example).

### Example business flow

Run after configuring a database and authorized measurement provider (or
dev-mode fixture for EA). Use UUIDs returned by creates in subsequent paths.
For a product with identity axes, configure them before creating variants;
this example uses a standard variant with a descriptive attribute.

```sh
# Example IDs for a local private development environment; BFF supplies these in production.
C=00000000-0000-0000-0000-000000000001
P=00000000-0000-0000-0000-000000000002
ROOT=http://localhost:8080/api/v1
api() { curl --fail-with-body -sS -H "Authorized-Company-Ids: $C" \
  -H "Company-Id: $C" -H "User-Id: example-actor" -H "Process-Id: $P" \
  -H 'Content-Type: application/json' "$@"; }
ITEM=$(api -X POST "$ROOT/catalog-items/create" -d '{"code":"MUG","name":"Mug","itemType":"PHYSICAL_PRODUCT"}' | jq -r .data.id)
VAR=$(api -X POST "$ROOT/variants/create" -d "{\"itemId\":\"$ITEM\",\"sku\":\"MUG-EA\",\"unitOfMeasureCode\":\"EA\"}" | jq -r .data.id)
ATTR=$(api -X POST "$ROOT/attribute-definitions/create" -d '{"code":"COLOR","name":"Color","dataType":"TEXT"}' | jq -r .data.id)
api -X PUT "$ROOT/item-attribute-configurations/set/$ITEM/$ATTR" -d '{"scope":"VARIANT","isRequired":true}'
api -X PUT "$ROOT/variant-attribute-values/set/$ITEM/$VAR/$ATTR" -d '{"type":"TEXT","value":"blue"}'
BRAND=$(api -X POST "$ROOT/brands/create" -d '{"code":"HOUSE","name":"House"}' | jq -r .data.id)
CATEGORY=$(api -X POST "$ROOT/categories/create" -d '{"code":"MUGS","name":"Mugs"}' | jq -r .data.id)
api -X PUT "$ROOT/item-brands/replace/$ITEM" -d "{\"brandIds\":[\"$BRAND\"]}"
api -X PUT "$ROOT/item-categories/replace/$ITEM" -d "{\"categoryIds\":[\"$CATEGORY\"]}"
api -X POST "$ROOT/variants/activate/$ITEM/$VAR"
api -X POST "$ROOT/catalog-items/activate/$ITEM"
api "$ROOT/catalog-items/get/$ITEM"
api "$ROOT/catalog-items/list?name=Mug&available=true"
```

### CI and releases

[Catalog CI](.github/workflows/ci.yml) runs Java 25 tests and builds on push/PR.
Its manual integration suite uses disposable PostgreSQL 19 and RabbitMQ containers
with measurement stubs. The native container check can also be run manually.

[Native delivery](.github/workflows/deploy-native-vps.yml) checks the release on
PRs targeting main. A push to main (including a merge) or manual dispatch from
main also publishes to GHCR and deploys through the production environment.
Review the [VPS prerequisites and recovery procedure](deployment/README.md)
before merging. The production service is private behind a trusted BFF.
