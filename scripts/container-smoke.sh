#!/usr/bin/env bash
# Disposable local smoke test; never connects to an external database.
set -euo pipefail
image="${1:?Provide a locally built image}"
name="catalog-smoke-$(date +%s)-$$"
cleanup() {
    docker rm -f "$name-app" "$name-db" >/dev/null 2>&1 || true
    docker network rm "$name" >/dev/null 2>&1 || true
}
trap cleanup EXIT
docker network create "$name" >/dev/null
docker run -d --name "$name-db" --network "$name" -e POSTGRES_DB=catalog \
    -e POSTGRES_USER=catalog -e POSTGRES_PASSWORD=disposable postgres:19 >/dev/null
for i in {1..60}; do
    if docker exec "$name-db" pg_isready -U catalog -d catalog >/dev/null; then break; fi
    sleep 1
done
docker run -d --name "$name-app" --network "$name" -p 127.0.0.1::9000 \
    -e DB_REACTIVE_URL="postgresql://$name-db:5432/catalog" \
    -e DB_JDBC_URL="jdbc:postgresql://$name-db:5432/catalog" \
    -e DB_USERNAME=catalog -e DB_PASSWORD=disposable \
    -e DB_MIGRATION_USERNAME=catalog -e DB_MIGRATION_PASSWORD=disposable \
    -e OUTBOX_MODE=disabled "$image" >/dev/null
address=$(docker port "$name-app" 9000/tcp)
for i in {1..90}; do
    if curl --silent --fail "http://$address/q/health/ready" >/dev/null; then
        curl --fail "http://$address/q/health/live"
        exit 0
    fi
    sleep 2
done
docker logs "$name-app"
exit 1
