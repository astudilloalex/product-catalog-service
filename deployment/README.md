# Delivery and private operations

Build on Java 25 with the checked-in verified Gradle wrapper:
```sh
VERSION=1.0.0
./gradlew test build -PartifactVersion="$VERSION"
podman build -f src/main/docker/Dockerfile.jvm --build-arg ARTIFACT_VERSION="$VERSION" \
  --build-arg SOURCE_REVISION="$(git rev-parse HEAD)" -t localhost/product-catalog-service:"$VERSION" .
```

For a native artifact, use `./gradlew build -PartifactVersion="$VERSION"
-Dquarkus.native.enabled=true -Dquarkus.native.container-build=true` and
`Dockerfile.native`. Allow at least 8 GB RAM, 4 CPUs, 20 GB disk and a
container runtime for Mandrel. Use `NATIVE_BUILDER_IMAGE` and the Dockerfile
`RUNTIME_IMAGE` build argument to pin the supported Java 25 builder/runtime
or UBI 9.7 runtime by digest in release automation. Archive ordering and
timestamps are reproducible, versions explicit; native toolchain and image
digest must also match for repeatable releases.

## Native release workflow

[Deploy native image to VPS](../.github/workflows/deploy-native-vps.yml)
follows Company Registry at `dbca0ca`. Pull requests exercise the configuration,
rollback, Java tests, Mandrel build and native smoke tests with disposable PostgreSQL 18 and 19 databases.
The validation job has read-only repository permissions. The full RabbitMQ
integration suite stays opt-in under Catalog CI.

Only a push to main or a manual dispatch on main can publish the tested
linux/amd64 image to `ghcr.io/astudilloalex/product-catalog-service` with
`sha-<commit>` and `latest` tags. The VPS pulls the commit tag. Before publication
and deployment the workflow checks that main still points to this commit.
The deploy job alone uses the GitHub environment `production`. Restrict its
deployment branches to main and configure reviewers if approval is required.

### GitHub environment

| Setting | Source and use |
| --- | --- |
| `VPS_HOST`, `VPS_USER`, `VPS_SSH_PRIVATE_KEY`, `VPS_SSH_KNOWN_HOSTS` | Secrets for SSH on port 22 and strict host key verification. |
| `DB_PASSWORD`, `FLYWAY_DB_PASSWORD` | Distinct secrets for `product_catalog_runtime` and `product_catalog_migration`. The latter maps to `DB_MIGRATION_PASSWORD` (also accepted as a fallback secret). |
| `DB_USERNAME`, `FLYWAY_DB_USERNAME` | Optional secrets or variables matching the roles above. The renderer checks the exact names. |
| `DB_REACTIVE_URL`, `DB_JDBC_URL` | Optional paired secrets or variables using the same private alias, port 5432 and database `product_catalog_service`. Default alias is `postgresql`. |
| `POSTGRES_CONTAINER` | Optional Podman container name for local psql checks, default `postgresql`. |
| `MEASUREMENT_BASE_URL` | Internal Measurement Reference origin. The deployment template uses `http://measurement-reference-service:8080` without an API path. |
| `OUTBOX_MODE` | Defaults to `disabled`. Use `stored-only` for durable local events. For `published`, configure `RABBITMQ_HOST`, `RABBITMQ_PORT` and secret `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`. Confirm broker access to the default virtual host first. |

See [production defaults](product-catalog.env.example). Never source a generated
file or commit real credentials. Publishing uses the job token. A private GHCR
package also needs read access from the VPS via a private persistent
`~/.config/containers/auth.json`. Prefer a read-only registry identity.

## One-time VPS setup

1. Use the existing rootless deployment user on amd64 with lingering enabled,
   Python 3, Podman Quadlet, systemd user services and SSH. Preserve the existing
   `internal-services.network` and `messaging.network` units.
2. Reuse the infrastructure-managed `postgresql.network` unit. Confirm PostgreSQL
   already belongs to that network under the same rootless user. The deployment
   supports an explicit `NetworkName=postgresql` or Quadlet's default
   `systemd-postgresql`. The database may also belong to other services' networks.
   The catalog ships no network definitions and never restarts PostgreSQL.
   Keep the database DNS alias (`postgresql` by default) available on this network.
3. Use PostgreSQL 18 or newer with native `uuidv7()` and the two dedicated roles above. **Skip provisioning for
   a database already created in pgAdmin.** For a new database only, an
   administrator can run `psql -X -d postgres -f deployment/database/provision.sql`
   with both passwords supplied through the protected process environment.
   Review [the catalog-specific access rules](database/product-catalog-pg_hba.conf.example)
   with the infrastructure owner. Enforce SCRAM and restrict these roles to the
   catalog database. Keep the database on private networks.
4. Restrict business ingress to the BFF on `product-catalog-service:8080`.
   Enforce this with infrastructure policy before allowing traffic. Membership
   of the three shared Podman networks alone cannot authenticate callers.
   The BFF replaces untrusted context headers. The VPS also exposes the API on
   `127.0.0.1:8084` only, forwarding to container port 8080. Reserve this port
   for the catalog and restrict local access to trusted processes, since they
   can reach the API directly. Keep it off public proxies. Management listens
   only on container loopback, port 9000.
5. Start with the committed 256 MiB memory, 50% CPU and 128 task limits.
   Measure load before adjusting them. Back up before any schema change.

## Deployment checks

The SSH job stages private files, checks PostgreSQL membership, roles and
UUIDv7 support, then pulls the image before changing the running service.
The installer acquires a lock, atomically replaces files under
`/home/containers/deployment/env/` and `~/.config/containers/systemd/`,
then restarts only `product-catalog-service.service`. Flyway owns schema changes.
The verifier checks that the catalog and PostgreSQL share the same network,
grants DML on the 16 catalog tables, revokes
access to Flyway history, and checks liveness, readiness and Prometheus metrics.
Update [the grant list](database/grant-runtime.sql) for new application tables.

Run these diagnostics privately on the VPS:

```sh
systemctl --user is-active product-catalog-service.service
podman port product-catalog-service 8080/tcp
curl -fsS http://127.0.0.1:8084/q/openapi >/dev/null
podman exec product-catalog-service curl -fsS http://127.0.0.1:9000/q/health/ready
journalctl --user -u product-catalog-service.service --lines 80
```

Run deployment tests locally with `python3 -B -m unittest discover -s deployment/tests -v`.
Run `scripts/container-smoke.sh <local-image> 18` and repeat with `19` using Docker.
Both runs exercise the production database checks, Flyway and the same native image.

## Health and telemetry

- Private management port: /q/health/live checks the service process only;
  /q/health/ready checks reactive PostgreSQL and, only in published outbox
  mode, connectivity to RabbitMQ (no publication). Disabled and stored-only
  mark broker check UP without contacting it. Failure yields 503 with
  sanitized check names/statuses. Readiness does not contact measurement.
- Application port: /q/openapi contains all maintained REST operations.
- /q/metrics on management: HTTP server request timers, database transaction
  timers (kind read/write and outcome success/failure), and outbox backlog,
  age and delivery counters. No company, actor or identifier metric tags.
- Production console logs are JSON. Trusted request context provides processId,
  userId (opaque actor identifier, not email or name), and companyId when
  a company is selected; cross-company requests without selection omit it.
  No tenant or credentials. Keep logs private and apply retention controls.
- OpenTelemetry SDK is disabled by default. Set OTEL_SDK_DISABLED=false and
  OTEL_EXPORTER_OTLP_ENDPOINT to an approved private OTLP endpoint to enable
  tracing. Never configure capture of sensitive headers or payloads.

## Backup and rollback

Before migration, run `bash deployment/vps/backup.sh NEW_PRIVATE_DIRECTORY`
with the migration password provided through protected `PGPASSWORD`. Validate
a restore separately and include the directory in encrypted off-host backups.
The installer restores the previous Quadlet and environment on startup or
verification failure. A failed first install removes the new service files.
It never reverses SQL migrations. Only ship backward-compatible migrations.


Keep the previous immutable image and environment configuration. Stop the
new service, restore the previous image/config, reload the user systemd
units and restart only if the database schema and event contract are backward
compatible. Back up before a migration; never edit applied Flyway scripts,
purge outbox rows or run Flyway clean. If an incompatible schema has already
been applied, use an approved forward migration or controlled backup
restoration instead.
