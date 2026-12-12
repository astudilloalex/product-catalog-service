#!/usr/bin/env bash
# Disposable PostgreSQL and the exact release image. Never use live settings.
set -Eeuo pipefail
image="${1:?Provide a locally built image}"
postgres_version="${2:-19}"
name="catalog-smoke-$(date +%s)-$$"
scratch="$(mktemp -d)"
cleanup() {
    docker rm -f "$name-app" "$name-db" >/dev/null 2>&1 || true
    docker network rm "$name" >/dev/null 2>&1 || true
    rm -f "$scratch/catalog.env"
    rmdir "$scratch"
}
trap cleanup EXIT
docker network create --internal "$name" >/dev/null
docker run -d --name "$name-db" --network "$name" --network-alias postgresql \
    -e POSTGRES_PASSWORD=disposable "postgres:$postgres_version" >/dev/null
for _ in {1..60}; do
    if docker exec "$name-db" pg_isready -h 127.0.0.1 -U postgres >/dev/null; then break; fi
    sleep 1
done
docker exec -i -e DB_PASSWORD=runtime-test -e FLYWAY_DB_PASSWORD=migration-test "$name-db" \
    psql -X -U postgres -d postgres < deployment/database/provision.sql
# Exercise the same SQL and validation as the VPS before starting Flyway.
python3 -c 'import runpy; print(runpy.run_path("deployment/vps/verify.py")["PREFLIGHT"])' |
    docker exec -i -e PGPASSWORD=migration-test "$name-db" psql -XAtq -v ON_ERROR_STOP=1 \
        -h 127.0.0.1 -U product_catalog_migration -d product_catalog_service |
    python3 -c 'import runpy, sys; runpy.run_path("deployment/vps/verify.py")["validate_preflight"](sys.stdin.read().strip())'
env -i PATH="$PATH" DB_PASSWORD=runtime-test DB_MIGRATION_PASSWORD=migration-test \
    python3 deployment/vps/render-env.py deployment/product-catalog.env.example "$scratch/catalog.env"
docker run -d --name "$name-app" --network "$name" --env-file "$scratch/catalog.env" \
    --read-only --tmpfs /tmp --user 1001:1001 --cap-drop ALL --security-opt no-new-privileges \
    --pids-limit 128 --memory 256m --cpus 0.5 "$image" >/dev/null
management() {
    docker exec "$name-app" /usr/bin/curl -fsS --max-time 5 "http://127.0.0.1:9000/q/$1"
}
for _ in {1..90}; do
    if management health/ready >/dev/null 2>&1; then
        docker exec -i -e PGPASSWORD=migration-test "$name-db" psql -X -v ON_ERROR_STOP=1 \
            -h 127.0.0.1 -U product_catalog_migration -d product_catalog_service < deployment/database/grant-runtime.sql
        docker exec -e PGPASSWORD=runtime-test "$name-db" psql -X -v ON_ERROR_STOP=1 \
            -h 127.0.0.1 -U product_catalog_runtime -d product_catalog_service -c 'SELECT count(*) FROM catalog_items'
        management health/live
        management health/ready
        management metrics | grep '^# TYPE ' >/dev/null
        exit 0
    fi
    [[ "$(docker inspect --format '{{.State.Running}}' "$name-app")" == true ]] || break
    sleep 2
done
docker logs "$name-app"
exit 1
