# Legacy import: tichu-score-tracker → mittag

Imports the history of the old score-tracker app (Supabase) into mittag's Postgres.
The approach is decided in
[ADR 0008](../../../backend/mittag/docs/adr/0008-legacy-import-by-operator-run-sql-with-aligned-player-ids.md):
operator-run SQL scripts, not a Flyway migration and not the app's API.

| File | Purpose |
| --- | --- |
| `00_load_legacy_schema.sh` | Loads a `pg_dump` of the old app's tables into a `legacy` schema of the target db (drops any existing `legacy` schema first). |
| `01_align_player_ids.sql` | Rewrites mittag `players.id` to the legacy uuids (matched one-to-one by `name_key`), inserts missing legacy players, adds them to the target circle. One transaction with prechecks. |
| `02_import_rebel_princess.sql` | Imports every legacy `rp_games` as a FINISHED Rebel Princess Play. Team-mode/unknown round cards are excluded and reported. |
| `03_import_tichu.sql` | Imports legacy standalone games and match series (with their games). Invalid games, zero-game matches and out-of-range targets are skipped and reported. |
| `04_validate.sql` | Read-only validation: recomputes every Tichu score from the imported facts and compares with the legacy `total_score`, checks all row sets, round numbers, proposal sums, memberships and guest rules. Exits non-zero on any finding. |
| `run_import.sh` | Runs 01–04 in order against the target db. |
| `include_*.sql`, `round_card_map.sql` | Shared includes (`\i`), single source for the mappings. |

The scripts take the target circle's slug as a psql variable (`-v circle_slug=...`)
and otherwise use plain `psql` connection arguments / `PG*` env vars. They never read
`.env` files or hold credentials. Each phase is one transaction: a failed precheck
aborts with nothing written. The phases assume a **fresh target** — they refuse to run
when legacy ids are already present, so a re-run means resetting the target first.

## 0. Produce the two dumps (once, on a machine with the credentials)

Prod mittag db (from the VPS; pick one):

```bash
# inside the Coolify Postgres container on the VPS:
docker exec -i <postgres-container> pg_dump -U mittag -d mittag --no-owner > mittag-prod.sql
# or use a scheduled Coolify backup dump (custom format: restore with pg_restore)
scp <vps>:mittag-prod.sql .
```

Old score-tracker db (Supabase), only the eight tables the import reads. `OLD_DB_URL`
is the **direct connection** string from the Supabase dashboard (Project Settings →
Database → Connection string → Direct connection, host `db.<project-ref>.supabase.co`,
port 5432 — not the pooler on 6543; URL-encode special characters in the password):

```bash
pg_dump "$OLD_DB_URL" --no-owner --no-privileges --format=plain \
  --table=public.players \
  --table=public.games \
  --table=public.game_participants \
  --table=public.game_scores \
  --table=public.match_series \
  --table=public.match_participants \
  --table=public.rp_games \
  --table=public.rp_rounds \
  --table=public.rp_round_participants \
  --file=legacy-dump.sql
```

Without a local `pg_dump`, use the postgres image and redirect on the host (drop
`--file`, which would write inside the container):

```bash
docker run --rm postgres:17-alpine pg_dump "$OLD_DB_URL" \
  --no-owner --no-privileges --format=plain \
  --table=public.players --table=public.games --table=public.game_participants \
  --table=public.game_scores --table=public.match_series --table=public.match_participants \
  --table=public.rp_games --table=public.rp_rounds --table=public.rp_round_participants \
  > legacy-dump.sql
```

(The `supabase db dump` CLI can't restrict to these tables and drags in policies that
reference `auth.*`, which the loader would choke on — use `pg_dump` as above.)

### 0-alt. Full dump via the Supabase CLI (when direct port 5432 is unreachable)

On the free plan the direct host `db.<ref>.supabase.co` is IPv6-only. Dump everything
through the pooler in **session mode** (port 5432 on the pooler host; region from the
dashboard's connection strings; URL-encode the password), or through an SSH tunnel via
a host with IPv6:

```bash
npx supabase db dump \
  --db-url "postgresql://postgres.<ref>:<pass>@aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require" \
  --file=supabase-full.sql
# fallback: ssh -N -L 15432:db.<ref>.supabase.co:5432 <vps>
#           then --db-url "postgresql://postgres.<ref>:<pass>@127.0.0.1:15432/postgres?sslmode=require"
```

Restore the full dump into a scratch container (the Supabase image carries the
extensions; `ON_ERROR_STOP=0` tolerates role/policy statements that don't apply — the
public tables are what matter):

```bash
docker run -d --name legacy-full -e POSTGRES_PASSWORD=postgres -p 5598:5432 \
  public.ecr.aws/supabase/postgres:17.6.1.014
cat supabase-full.sql | docker exec -i legacy-full psql -U postgres -d postgres -v ON_ERROR_STOP=0 -q -f -
```

From the restored container, produce the 8-table dump the loader consumes, then
continue with section 1:

```bash
docker exec -i legacy-full pg_dump -U postgres -d postgres --no-owner --no-privileges --format=plain \
  --table=public.players --table=public.games --table=public.game_participants \
  --table=public.game_scores --table=public.match_series --table=public.match_participants \
  --table=public.rp_games --table=public.rp_rounds --table=public.rp_round_participants \
  > legacy-dump.sql
```

The scratch container is also handy to inspect the old data before importing:
`docker exec -i legacy-full psql -U postgres -d postgres`.

## 1. Local rehearsal (do this first, repeat until 04 passes clean)

```bash
# fresh local Postgres from deploy/local/mittag (drops its volume with -v!):
cd deploy/local/mittag
docker compose down -v && docker compose up -d --wait
cd ../../..

# restore the prod dump into the local db (db/user/password per that folder's compose:
# mittag/mittag/mittag, port 5433):
psql -h localhost -p 5433 -U mittag -d mittag -v ON_ERROR_STOP=1 -f mittag-prod.sql

# load the old app's tables into the legacy schema, then run the phases:
deploy/import/legacy/00_load_legacy_schema.sh legacy-dump.sql -h localhost -p 5433 -U mittag -d mittag
deploy/import/legacy/run_import.sh ptv -h localhost -p 5433 -U mittag -d mittag
```

**No `psql` on the host? Run everything through the compose container.** The scripts
honor a `PSQL` environment variable (unquoted, so it may be a multi-word command). Copy
the scripts into the container first, because the phases `\i` their includes relative to
psql's working directory. From the repo root — note the **absolute** compose path, since
`run_import.sh` `cd`s into its own folder:

```bash
REPO="$(pwd)"
COMPOSE="$REPO/deploy/local/mittag/docker-compose.yml"

# restore the prod dump into the local db:
cat mittag-prod.sql | docker compose -f "$COMPOSE" exec -T postgres \
  psql -U mittag -d mittag -v ON_ERROR_STOP=1 -q -f -

# make the scripts visible inside the container (for the \i includes):
docker compose -f "$COMPOSE" cp deploy/import/legacy postgres:/tmp/legacy-import

export PSQL="docker compose -f $COMPOSE exec -T -w /tmp/legacy-import postgres psql -U mittag -d mittag"
$PSQL -v ON_ERROR_STOP=1 -q -c "SELECT 1"   # sanity: no password needed on the container's local socket

deploy/import/legacy/00_load_legacy_schema.sh legacy-dump.sql
deploy/import/legacy/run_import.sh ptv
```

`04_validate.sql` prints the findings and the final counts; it must report
`error_findings = 0`. Then boot the backend against the local db
(`deploy/local/mittag/dev-backend.sh`) and click through the circle `ptv`: play lists,
a match with its games, a Rebel Princess play with its rounds, player statistics.

To re-run after a change: `docker compose down -v && docker compose up -d --wait` in
`deploy/local/mittag`, restore the prod dump again, then 00 + `run_import.sh` again.

## 2. Production run (only after the rehearsal passed)

1. Take a fresh backup first (Coolify scheduled backup, or `pg_dump` as above) and copy
   it off the VPS.
2. Copy this folder and the legacy dump to the VPS, and the folder into the Postgres
   container (the phases `\i` their includes, so psql must see the files):

```bash
scp -r deploy/import/legacy legacy-dump.sql <vps>:/tmp/
ssh <vps> 'docker cp /tmp/legacy-import <postgres-container>:/tmp/legacy-import'
```

3. Load the legacy schema, streaming the rewritten dump through the container's psql.
   Same rewrite as `00_load_legacy_schema.sh`: `public.` → `legacy.`, and the Supabase
   leftovers (RLS policies / grants referencing roles the target has not, e.g. `anon`)
   are dropped. The `DROP SCHEMA` first makes this re-runnable after a failed attempt:

```bash
ssh <vps> 'docker exec -i <postgres-container> psql -U mittag -d mittag -v ON_ERROR_STOP=1 \
  -q -c "DROP SCHEMA IF EXISTS legacy CASCADE; CREATE SCHEMA legacy;"'
sed -e 's/public\./legacy./g' \
    -e '/^CREATE POLICY /d' -e '/^ALTER POLICY /d' \
    -e '/^GRANT /d' -e '/^REVOKE /d' \
    legacy-dump.sql \
  | ssh <vps> 'docker exec -i <postgres-container> psql -U mittag -d mittag -v ON_ERROR_STOP=1 -q -f -'
```

4. Run the phases inside the container, with the imported folder as working directory:

```bash
for f in 01_align_player_ids 02_import_rebel_princess 03_import_tichu 04_validate; do
  ssh <vps> "docker exec -i -w /tmp/legacy-import <postgres-container> psql -U mittag -d mittag \
    -v ON_ERROR_STOP=1 -v circle_slug=ptv -f $f.sql" || exit 1
done
```

Watch for `error_findings = 0` from 04.

## 3. Rollback

Restore the backup taken in step 2.1 (`psql -f mittag-prod.sql` into a fresh db, or
`pg_restore` for a custom-format dump). The import writes only rows whose ids come from
the legacy db (plus the player-id rewrite in 01), so a restore fully undoes it.

## Mapping reference

The row-level mappings (teams → seats, calls, double-win positions, match statuses,
round-card letters, guests) are documented in ADR 0008 and implemented in the phase
scripts; the shared mapping tables live in `round_card_map.sql` and the
`include_*.sql` files.
