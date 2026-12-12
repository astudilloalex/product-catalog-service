#!/usr/bin/env bash
# Create one consistent logical snapshot.
set -Eeuo pipefail
umask 077
readonly destination="${1:?Usage: backup.sh NEW_PRIVATE_DIRECTORY [POSTGRES_CONTAINER]}"
readonly postgres_container="${2:-postgresql}"
: "${PGPASSWORD:?Supply the migration/backup role password through the protected environment}"
export PGPASSWORD
[[ ! -e "${destination}" && ! -L "${destination}" ]] || { printf 'Backup destination must be new\n' >&2; exit 1; }
mkdir -m 700 -- "${destination}"
podman exec --env PGPASSWORD "${postgres_container}" pg_dump \
  --host=127.0.0.1 --username="${PGUSER:-product_catalog_migration}" \
  --dbname=product_catalog_service --format=custom --no-owner --no-acl \
  > "${destination}/product_catalog_service.dump"
podman exec -i "${postgres_container}" pg_restore --list \
  < "${destination}/product_catalog_service.dump" > /dev/null
(
  cd -- "${destination}"
  sha256sum product_catalog_service.dump > SHA256SUMS
)
printf 'Hand this private directory to the existing encrypted off-VPS backup job.\n'
