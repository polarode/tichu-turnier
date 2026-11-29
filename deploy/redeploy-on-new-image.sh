#!/usr/bin/env bash
#
# Redeploys a Coolify resource when its GHCR image tag points at a new digest.
#
# Runs on the VPS from cron (see "Auto-deploy" in deploy/README.md). It only
# makes outbound requests to GHCR and calls Coolify on localhost, so the
# Coolify dashboard port can stay locked to the operator's IP.
#
# Config (sourced, keep it root-only: chmod 600):
#   COOLIFY_URL=http://127.0.0.1:8000
#   COOLIFY_TOKEN=<API token with the "deploy" permission>
#   TARGETS=(
#     "polarode/tichu-turnier:latest <coolify-resource-uuid>"
#     "polarode/tichu-turnier/mittag-backend:latest <coolify-resource-uuid>"
#     "polarode/tichu-turnier/mittag-frontend:latest <coolify-resource-uuid>"
#   )
#
# The last deployed digest per resource lives in STATE_DIR. The first run only
# records the current digest; it deploys nothing.

set -euo pipefail

CONFIG=${REDEPLOY_CONFIG:-/etc/redeploy-on-new-image.conf}
STATE_DIR=${REDEPLOY_STATE_DIR:-/var/lib/redeploy-on-new-image}

# shellcheck source=/dev/null
source "$CONFIG"
: "${COOLIFY_URL:?COOLIFY_URL is not set in $CONFIG}"
: "${COOLIFY_TOKEN:?COOLIFY_TOKEN is not set in $CONFIG}"
mkdir -p "$STATE_DIR"

# The digest GHCR currently serves for <repo>:<tag>; the packages are public,
# so an anonymous pull token is enough.
remote_digest() {
  local repo=$1 tag=$2 token
  token=$(curl -fsS "https://ghcr.io/token?scope=repository:${repo}:pull" |
    sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
  curl -fsSI \
    -H "Authorization: Bearer ${token}" \
    -H "Accept: application/vnd.oci.image.index.v1+json" \
    -H "Accept: application/vnd.docker.distribution.manifest.list.v2+json" \
    -H "Accept: application/vnd.oci.image.manifest.v1+json" \
    -H "Accept: application/vnd.docker.distribution.manifest.v2+json" \
    "https://ghcr.io/v2/${repo}/manifests/${tag}" |
    tr -d '\r' | awk -F': ' 'tolower($1) == "docker-content-digest" { print $2 }'
}

status=0
for target in "${TARGETS[@]}"; do
  read -r image uuid <<<"$target"
  repo=${image%:*}
  tag=${image##*:}
  state_file="$STATE_DIR/$uuid"

  if ! digest=$(remote_digest "$repo" "$tag") || [[ -z "$digest" ]]; then
    echo "$image: could not read the digest from GHCR" >&2
    status=1
    continue
  fi

  if [[ ! -f "$state_file" ]]; then
    echo "$image: first run, recording $digest without deploying"
    echo "$digest" >"$state_file"
    continue
  fi

  [[ "$(cat "$state_file")" == "$digest" ]] && continue

  echo "$image: new digest $digest, deploying $uuid"
  if curl -sS --fail-with-body -X POST -H "Authorization: Bearer ${COOLIFY_TOKEN}" \
    "${COOLIFY_URL}/api/v1/deploy?uuid=${uuid}&force=false"; then
    echo
    # Recorded only after Coolify accepted the deploy, so a failure retries.
    echo "$digest" >"$state_file"
  else
    echo
    echo "$image: the deploy call to Coolify failed" >&2
    status=1
  fi
done
exit "$status"
