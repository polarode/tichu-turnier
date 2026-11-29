#!/usr/bin/env bash
# Run the Mittag backend locally on the host, against the `mittag` database of the compose postgres.
#
# Mirrors scripts/dev-backend.sh:
#   - picks POSTGRES_PORT, OWNER_EMAIL and OWNER_PASSWORD_HASH out of `.env` (the same Owner as
#     turnier) and un-escapes the hash's `$$` back to `$` before handing it to Spring
#   - points SPRING_DATASOURCE_URL at localhost:${POSTGRES_PORT}/mittag (compose publishes
#     Postgres on that port; application.yml's default only matches 5432)
#   - the mittag role and database come from scripts/postgres-init (fresh pgdata volume only)
#
# Usage:
#   scripts/dev-mittag.sh           # from anywhere; cd's into backend/ itself
#
# Serves on http://localhost:8081 (application.yml's default port).
#
# Requires either a running Postgres on ${POSTGRES_PORT} or the compose postgres
# service (started automatically if docker is available).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$ROOT/.env"

if [[ -f "$ENV_FILE" ]]; then
  while IFS='=' read -r key value; do
    key="${key//$'\r'/}"
    value="${value//$'\r'/}"
    value="${value%\"}"
    value="${value#\"}"
    case "$key" in
      POSTGRES_PORT | OWNER_EMAIL | OWNER_PASSWORD_HASH) export "$key=$value" ;;
    esac
  done < "$ENV_FILE"

  if [[ -n "${OWNER_PASSWORD_HASH:-}" && "$OWNER_PASSWORD_HASH" == *'$$'* ]]; then
    OWNER_PASSWORD_HASH="${OWNER_PASSWORD_HASH//\$\$/\$}"
    export OWNER_PASSWORD_HASH
  fi
else
  echo "dev-mittag: no .env at $ROOT/.env — owner bootstrap will be skipped; continuing." >&2
fi

POSTGRES_PORT="${POSTGRES_PORT:-5432}"
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:${POSTGRES_PORT}/mittag"

if ! (exec 3<>"/dev/tcp/localhost/${POSTGRES_PORT}") 2>/dev/null; then
  echo "dev-mittag: nothing listening on localhost:${POSTGRES_PORT}; trying 'docker compose up -d postgres'..." >&2
  (cd "$ROOT" && docker compose up -d postgres) >&2 || {
    echo "dev-mittag: could not start postgres. Start a Postgres on localhost:${POSTGRES_PORT} yourself." >&2
    exit 1
  }
fi

cd "$ROOT/backend"
exec ./gradlew :mittag:bootRun
