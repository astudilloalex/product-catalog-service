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
digest must also match for repeatable releases. No image is published by CI.

## Rootless Podman / Quadlet example

On an authorized deployment host, copy the two files under `quadlet/` to
`~/.config/containers/systemd/`. Copy the environment template to
`~/.config/product-catalog/product-catalog.env` with mode 0600; replace secret
placeholders using the approved secret store. Never commit this file.
Set the image tag and private network membership to match your environment.
The network example is internal; attach the BFF, database, measurement
service, optional broker and telemetry collector to the appropriate private
network or provision equivalent private routing. Network peer access is not
authentication; restrict ingress to the trusted BFF. No host port is exposed
by default. Management must only be reachable by private monitoring peers,
with network policy/proxy rules restricting it separately from business traffic.
Use the configured container ports, not hardcoded host ports.

```sh
systemctl --user daemon-reload
systemctl --user start product-catalog.service
systemctl --user status product-catalog.service
journalctl --user -u product-catalog.service
```

Install/start commands are examples, not deployment automation. The service
runs as UID 1001, with no root or privileged container requirement. Set
HTTP_PORT and MANAGEMENT_PORT to distinct ports. Use a dedicated PostgreSQL
19 database, separate migration and runtime roles, and [bootstrap
instructions](../docs/database/README.md). Flyway applies migrations at
startup using migration credentials; Hibernate validates schema only.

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

## Rollback

Keep the previous immutable image and environment configuration. Stop the
new service, restore the previous image/config, reload the user systemd
units and restart only if the database schema and event contract are backward
compatible. Back up before a migration; never edit applied Flyway scripts,
purge outbox rows or run Flyway clean. If an incompatible schema has already
been applied, use an approved forward migration or controlled backup
restoration instead. Native evidence and real server validation are outside
this implementation; the optional CI smoke test uses disposable containers.
