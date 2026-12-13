#!/usr/bin/env bash
# 00_load_legacy_schema.sh — load a pg_dump of the old score-tracker's tables into the
# "legacy" schema of the target database (ADR 0008). See README.md for the pg_dump
# command that produces a suitable dump: it must contain only the public schema's
# tables. Every "public." reference in the dump is rewritten to "legacy.".
#
# Usage:
#   ./00_load_legacy_schema.sh <legacy-dump.sql> [psql connection args...]
#
# Examples:
#   ./00_load_legacy_schema.sh legacy-dump.sql -h localhost -p 5433 -U mittag -d mittag
#   PSQL=psql PGHOST=... ./00_load_legacy_schema.sh legacy-dump.sql
#
# PSQL may point to a wrapper (e.g. one that runs psql inside a docker container).
# Any existing "legacy" schema is dropped first, so this script is safely re-runnable.
set -euo pipefail

DUMP="${1:?usage: 00_load_legacy_schema.sh <legacy-dump.sql> [psql args...]}"
shift
# PSQL is deliberately unquoted when used: set it to a multi-word command to run psql
# inside a container, e.g. PSQL="docker compose exec -T postgres psql -U mittag -d mittag"
PSQL="${PSQL:-psql}"

$PSQL "$@" -v ON_ERROR_STOP=1 -q -c 'DROP SCHEMA IF EXISTS legacy CASCADE; CREATE SCHEMA legacy;'
# Rewrite public. -> legacy., and drop Supabase leftovers the target db has no roles for
# (RLS policies / grants referencing anon, authenticated, service_role, ...).
sed -e 's/public\./legacy./g' \
    -e '/^CREATE POLICY /d' -e '/^ALTER POLICY /d' \
    -e '/^GRANT /d' -e '/^REVOKE /d' \
    "$DUMP" | $PSQL "$@" -v ON_ERROR_STOP=1 -q -f -
echo "00: legacy schema loaded from $DUMP"
