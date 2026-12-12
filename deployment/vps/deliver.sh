#!/usr/bin/env bash
# Runs only in the GitHub Actions production job.
set -Eeuo pipefail
umask 077
: "${VPS_HOST:?Missing VPS_HOST}" "${VPS_USER:?Missing VPS_USER}"
: "${VPS_SSH_PRIVATE_KEY:?Missing VPS_SSH_PRIVATE_KEY}" "${VPS_SSH_KNOWN_HOSTS:?Missing VPS_SSH_KNOWN_HOSTS}"
[[ "$VPS_USER" =~ ^[a-zA-Z_][a-zA-Z0-9_.-]*$ && "$VPS_HOST" =~ ^[a-zA-Z0-9][a-zA-Z0-9.-]*$ ]]
[[ "$IMAGE_REFERENCE" == "ghcr.io/astudilloalex/product-catalog-service:sha-$GITHUB_SHA" ]]
remote="$VPS_USER@$VPS_HOST"
stage=".local/share/product-catalog-service/deploy-$GITHUB_RUN_ID-$GITHUB_RUN_ATTEMPT"
keys="$(mktemp -d)"
options=(-i "$keys/id" -o BatchMode=yes -o IdentitiesOnly=yes -o Port=22 -o ConnectTimeout=15
         -o StrictHostKeyChecking=yes -o "UserKnownHostsFile=$keys/known_hosts")
staged=false
cleanup() {
  if [[ "$staged" == true ]]; then
    ssh "${options[@]}" "$remote" "rm -f '$stage'/product-catalog-service.env '$stage'/product-catalog-service.container.template '$stage'/deploy.sh '$stage'/render-env.py '$stage'/verify.py '$stage'/grant-runtime.sql; rmdir '$stage'" ||
      echo '::warning::Check the private VPS staging directory for leftover files'
  fi
  rm -f "$keys/id" "$keys/known_hosts"
  rmdir "$keys"
}
trap cleanup EXIT
printf '%s\n' "$VPS_SSH_PRIVATE_KEY" > "$keys/id"
printf '%s\n' "$VPS_SSH_KNOWN_HOSTS" > "$keys/known_hosts"
unset VPS_SSH_PRIVATE_KEY VPS_SSH_KNOWN_HOSTS
ssh "${options[@]}" "$remote" "umask 077; mkdir -p .local/share/product-catalog-service && mkdir '$stage'"
staged=true
scp "${options[@]}" deployment/quadlet/product-catalog-service.container.template \
  deployment/vps/{deploy.sh,render-env.py,verify.py} deployment/database/grant-runtime.sql \
  "$RUNNER_TEMP/product-catalog-service.env" "$remote:$stage/"
ssh "${options[@]}" "$remote" \
  "chmod 600 '$stage/product-catalog-service.env' && bash '$stage/deploy.sh' '$IMAGE_REFERENCE' '$stage' '$stage/product-catalog-service.env'"
