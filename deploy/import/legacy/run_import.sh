#!/usr/bin/env bash
# run_import.sh — run the import phases 01-04 in order against the target database
# (ADR 0008). Each phase is one transaction and aborts on any failed precheck, so a
# failed run leaves no partial state; reset the target from the prod dump and re-run.
#
# Usage:
#   ./run_import.sh <circle-slug> [psql connection args...]
#
# Examples:
#   ./run_import.sh ptv -h localhost -p 5433 -U mittag -d mittag
#   PSQL=psql PGHOST=... PGPORT=... PGUSER=... PGDATABASE=... ./run_import.sh ptv
#
# The scripts must run from this directory (they \i their includes relatively).
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# PSQL is deliberately unquoted when used: set it to a multi-word command to run psql
# inside a container, e.g. PSQL="docker compose exec -T -w /tmp/legacy-import postgres psql -U mittag -d mittag"
PSQL="${PSQL:-psql}"
CIRCLE_SLUG="${1:?usage: run_import.sh <circle-slug> [psql args...]}"
shift || true

cd "$HERE"
for phase in 01_align_player_ids 02_import_rebel_princess 03_import_tichu 04_validate; do
    echo "=== $phase ==="
    $PSQL "$@" -v ON_ERROR_STOP=1 -v circle_slug="$CIRCLE_SLUG" -f - < "$phase.sql"
done
echo "=== import done, validation passed ==="
