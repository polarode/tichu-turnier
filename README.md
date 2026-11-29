# Tichu Turnier

A web app for running Tichu tournaments. Organizers set up a tournament and its
teams, start Swiss rounds (with a trio table when the team count is odd), and teams
sign in with a private access link to enter and confirm their own game results. The
organizer follows the standings live and teams see each other's entries as they happen;
the organizer then finishes and publishes the final ranking.
The UI ships in German and English with a light, dark and system theme.

This is a v2 rebuild of the earlier Supabase-based Tichu manager — same concept,
new architecture. Architectural decisions are recorded as ADRs in
[`docs/adr`](./docs/adr).

## Layout

```
tichu-turnier/
├── backend/     # Kotlin + Spring Boot (Gradle), hexagonal architecture
├── frontend/    # React 19 + Vite + TanStack (pnpm workspace)
├── deploy/      # docs for the single-origin production image
└── docs/        # ADRs and the operations runbook
```

See [`AGENTS.md`](./AGENTS.md) for the architecture conventions, and the README in
each subproject for its details.

## Status

- **Backend** — admin auth and account lifecycle (invite-gated onboarding, owner
  admin management, invite issuance), tournament and team setup (create, list, get,
  edit, delete with server-side validation), per-team private access links, and the
  full play loop: start a tournament, Swiss round pairing (with a trio table for odd
  team counts), team-session game entry, per-table confirm/retract, live standings,
  adjustable total rounds, start-next-round, and finish + publish of the final
  ranking. Organizer and teams each get a live Server-Sent-Events stream of
  tournament activity.
- **Frontend** — admin area (register/login, pending-approval, the tournament
  dashboard, create/edit, a tabbed tournament detail with rounds, standings and a
  progress card, the owner console and a changelog) and team area (access-link login,
  team overview, a scoring form, and per-table confirm/retract). Both areas update
  live over SSE with a Live badge, with no interval polling. All in de/en with a light/dark/system theme. The public spectator
  area is still a placeholder.

## Quick start

### Postgres + frontend (Docker), backend on the host

```bash
cd deploy/local/turnier
cp .env.example .env     # once; set the owner hash (see the file)
docker compose up        # Postgres + frontend dev server
./dev-backend.sh         # backend via ./gradlew :turnier:bootRun
```

Each app's local setup lives in `deploy/local/<app>/`: its `docker-compose.yml`, its
`.env.example` (copy to `.env` in the same folder) and `dev-backend.sh`.

- Backend on http://localhost:8080, frontend on http://localhost:3000
- Mittag backend on http://localhost:8081 via `deploy/local/mittag/dev-backend.sh`, using its own
  Postgres from `deploy/local/mittag/docker-compose.yml` on `localhost:5433` (started by the script)
- PostgreSQL data persists in the `pgdata` volume; the backend applies Flyway
  migrations on startup
- Postgres is published on `localhost:${POSTGRES_PORT:-5432}`. If 5432 is
  already taken on your machine, set `POSTGRES_PORT` in `deploy/local/turnier/.env`
  (e.g. `5434`; mittag's Postgres uses 5433).
- The first platform admin (owner) is provisioned at backend startup from
  `OWNER_EMAIL` + `OWNER_PASSWORD_HASH` in `deploy/local/turnier/.env`; registration alone only
  creates a pending account that an owner must approve. Set a bcrypt hash there to get in (see the file for the generation command).

### Backend

The dev script reads `deploy/local/turnier/.env` (owner credentials, `POSTGRES_PORT`),
un-escapes the compose `$$` escaping, points the datasource at
`localhost:${POSTGRES_PORT}`, starts Postgres via compose if nothing is listening, and
runs `./gradlew :turnier:bootRun`:

```bash
deploy/local/turnier/dev-backend.sh   # http://localhost:8080
```

Manual equivalent: Spring does not read `.env`, so it needs the owner credentials as
real environment variables with **single** `$` in the bcrypt hash, and the datasource
must be pointed at the port Postgres is actually published on:

```bash
cd backend
export OWNER_EMAIL='owner@example.com'
export OWNER_PASSWORD_HASH='$2y$10$…'   # single $ — undo the .env $$ escaping
export SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5433/tichu_turnier'
./gradlew :turnier:bootRun
./gradlew test                          # unit + integration tests (Testcontainers)
```

The schema is owned by Flyway (`backend/turnier/src/main/resources/db/migration`); data
lives in PostgreSQL and survives restarts.

### Frontend (without Docker)

```bash
cd frontend
pnpm install
pnpm dev:turnier         # http://localhost:3000
pnpm dev:mittag          # http://localhost:3001 (mittag backend on :8081)
pnpm typecheck && pnpm lint && pnpm test
```

The frontend expects the backend on `http://localhost:8080` (configurable via
`VITE_API_URL`); CORS for `http://localhost:3000` is enabled in the backend by
default.

## Architecture

**Backend (hexagonal / ports & adapters):**

- `domain` — entities and port interfaces, framework-free.
- `application/api` — inbound ports (use-case interfaces).
- `application/usecase` — use-case implementations (commands & queries).
- `infra` — adapters (REST, persistence, security) and all Spring wiring.
- All beans wired explicitly via `@Configuration` + `@Bean` — no `@Service`,
  `@Repository`, `@Component`, or `@Autowired` on business classes.
- PostgreSQL + Flyway for persistence; RFC 7807 problem details with stable,
  machine-readable error codes for the API.

**Frontend (layered, feature-oriented):**

- Data flow: `component → query hook → repository → axios → zod parse → mapper → domain`.
- `shared/i18n` — German and English catalogs plus the language switch; no
  hardcoded UI strings.
- `features` — feature folders (components, hooks, queries).
- `packages/ui` — reusable component library consumed by the apps.
- `packages/rules` — the Tichu game entry (model, schemas, `GameGrid`) shared by the apps.
- TanStack Router + Query, react-hook-form + zod, Tailwind CSS, Zustand.

## Operations

For the production deploy on the operator's VPS (Coolify), see
[`deploy/README.md`](./deploy/README.md) for the topology and image details,
and [`docs/operations.md`](./docs/operations.md) for the runbook: log
tailing, Postgres backups and restore drills, credential rotation, patching
and the monthly ops checklist.

For the production deploy of mittag, see [`deploy/mittag.md`](./deploy/mittag.md).

## CI

GitHub Actions runs the backend (`./gradlew build`) and the frontend
(`pnpm typecheck && pnpm lint && pnpm test && pnpm build`) on every push and pull
request.

## Troubleshooting

### "Refusing to claim … as the platform owner" in the startup log

The owner bootstrap only converges credentials into an account that already has the
`OWNER` role (that row can only have come from an earlier bootstrap). If someone
self-registered with the configured `OWNER_EMAIL` before it was configured, that row
exists without the `OWNER` role and is deliberately never promoted or overwritten.
Fix it once, then restart — the bootstrap converges the password hash from config:

```bash
docker compose -f deploy/local/turnier/docker-compose.yml exec postgres psql -U tichu -d tichu_turnier -c \
  "update admin_users set role='OWNER' where email='<owner-email>';"
```

(Or delete the row instead, if that account was never wanted.)

### Sign-in fails although the owner is configured

Check, in order:

- The startup log shows the owner bootstrap acting on your email (convergence or
  refusal — see above).
- The hash handed to Spring contains **single** `$`: a `$$…` value is compose's
  `.env` escaping and is not a valid bcrypt hash. `deploy/local/turnier/dev-backend.sh` handles
  this; a manual `export` must undo the escaping itself.
- The datasource URL points at the port Postgres is actually published on
  (`POSTGRES_PORT` from `deploy/local/turnier/.env`, not necessarily 5432).
