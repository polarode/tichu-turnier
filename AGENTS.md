# Architecture & conventions

This is a two-app monorepo. Read the relevant section before editing an area.

## Git & pushing

- **Never push.** Commit locally with Conventional Commits, but leave `git push` to the operator as a manual step. Do not run `git push`, `gh pr create` with immediate push, or anything else that publishes to the remote.

## Plan & tickets

- **Wayfinder map**: issue #27 on `polarode/tichu-turnier` — the authoritative plan. Work is organized as feature slices (S1–S11), each a child issue of the map with the full spec in its body. Invoke the wayfinder skill with the map to work through it.
- **Tickets**: GitHub Issues on `polarode/tichu-turnier`, collected in the "Tichu Turnier" project. Blocking is expressed as native GitHub issue dependencies (mirrored by a *Blocked by* line in the body). Sub-tickets are native sub-issues of their slice. Done work is simply closed; there are no status labels. The map's slice tickets carry only their `wayfinder:*` type label. Do not create local ticket files in the repo.
- **Status in the plan**: the map's Decisions-so-far section is an index, with one line per closed slice (name, link, one-line gist). Details live in the slice and its sub-tickets, never in the map.

## Conventional Commits

Use [Conventional Commits](https://www.conventionalcommits.org/) for all git commits:

```
<type>(<scope>): <description>

[optional body]

[optional footer]
```

**Types**:
- `feat`: new feature (triggers minor version bump)
- `fix`: bug fix (triggers patch version bump)
- `docs`: documentation changes only
- `refactor`: code change that neither fixes a bug nor adds a feature
- `test`: adding or updating tests only
- `chore`: maintenance tasks (build, CI, deps)
- `ci`: CI configuration changes
- `build`: build system changes

**Scope**: optional area in parentheses (e.g., `backend`, `frontend`, `plan`, `ci`)

**Examples**:
- `ci: Add GitHub Actions workflows for backend and frontend`
- `feat(backend): replace in-memory repo with Postgres + Flyway`
- `fix(frontend): resolve team token leak in magic link flow`
- `refactor(backend): extract Swiss pairing logic to domain layer`

Body/footer format:
- Use **imperative mood** in body: "add" not "added", "fix" not "fixed"
- Reference issues with `#<number>` (e.g., `refs #23`)

Commit messages should be **descriptive**, especially for the first commit of a PR.

## Changelog

The admin changelog (`frontend/apps/turnier/src/features/changelog/changelog.json`) tells
tournament organizers what changed. When a commit changes something an organizer or a team
can see or use (screens, settings, scoring rules, a fix they would notice), add a change in
that same commit under today's `YYYY-MM-DD` entry, creating the entry when it is missing.

- Each change is `{ "type": ..., "text": ... }`. The `type` is `feature` (something they
  could not do before), `improvement` (something that existed now works or looks better)
  or `fix` (something that was broken now works). The page shows the type as a badge and
  orders the changes feature > improvement > fix, so the file order within a day does not
  matter.
- Write in English, in plain organizer language: what they can now do or what behaves
  differently, with no ticket numbers or technical terms. Leave out a "Fixed:" prefix,
  because the badge already says it.
- CI, deployment, dependencies, refactors, backend-only hardening and owner-only tooling
  stay out.
- The entries are content, not UI, so they are exempt from the de/en catalog rule.

## Backend (`backend/`) — Kotlin + Spring Boot

One multi-project Gradle build. `backend/settings.gradle.kts` lists the modules; the
root `build.gradle.kts` declares the plugins (`apply false`) and the shared settings
(toolchain 21, JUnit platform, dependency locking) in `subprojects {}`. Every plugin and
library version lives in `gradle/libs.versions.toml` (Spring-BOM-managed libraries without
a version), and each module keeps its own `gradle.lockfile`.

```
backend/
├── settings.gradle.kts · build.gradle.kts · gradle/libs.versions.toml
├── auth-core/           # session-cookie auth mechanics (package auth), plain classes
├── tichu-core/          # pure Kotlin Tichu scoring (package tichu.rules), its GLOSSARY.md
├── turnier/             # the tournament app (packages turnier.*), its GLOSSARY.md
└── mittag/              # the Mittag app (packages mittag.*), its GLOSSARY.md and docs/adr
```

`tichu-core` is a plain library: no Spring, no Jackson, only the Kotlin stdlib at runtime.
It scores a game by position; each app wraps it, attaches its own ids and maps a
`TichuRuleViolation` to its own error codes (turnier: `domain/GameScoring.kt`).
`auth-core` holds the session-cookie mechanics (tokens, bcrypt, rate limiter, cookie factory,
a session filter base) as plain classes without `@Configuration`; each app's
`SecurityConfiguration` builds them from its own `app.auth.*` properties and keeps its own
ports, principals, route rules and session tables.

Each app module (`turnier`, `mittag`) is hexagonal (ports & adapters), and every rule in this
section applies to each of them. Dependencies point inward: `infra` → `application` → `domain`.
`domain` depends on nothing framework-specific. The tree is turnier's, as the example.

```
backend/turnier/src/main/kotlin/turnier/
├── domain/              # entities + port interfaces (RoundRepository). No Spring.
├── application/
│   ├── api/             # inbound ports: use-case interfaces (RecordGame, ListRounds, ...)
│   └── usecase/         # use-case implementations + UseCaseConfiguration (@Bean wiring)
├── infra/
│   ├── rest/            # controllers + RestConfiguration (@Bean) + error handling
│   └── persistence/     # JPA repository adapters (Postgres) + PersistenceConfiguration (@Bean)
├── vocabulary/          # shared exceptions / value types
└── main/                # @SpringBootApplication + @Import of every configuration
```

Rules:
- **All wiring via `@Configuration` + `@Bean`.** Do **not** annotate business
  classes with `@Service`/`@Repository`/`@Component`, and do not use
  `@Autowired`. Use cases and adapters are plain classes; a `*Configuration`
  class constructs them as beans.
- A use case implements an interface from `application/api`. Controllers depend on
  those interfaces, never on the implementations.
- The `domain` layer defines repository **interfaces** (ports); `infra/persistence`
  provides the implementation (adapter).
- `main/Application.kt` wires everything together with `@Import`.

Run checks:
```bash
cd backend
./gradlew :<module>:test  # one module's unit + integration tests, e.g. :turnier:test, :mittag:test
./gradlew build           # every module: compile + test + assemble
./gradlew :<module>:dependencies --write-locks  # after a dependency change, per module
```

### Mittag

- Business code goes into `mittag.core`, created with the first use case, which is hexagonal
  (`domain`, `application/{api,usecase}`, `infra/{rest,persistence}`, `vocabulary`). `mittag.main`
  holds `Application` and the `@Import`s. Each Game Type gets one package `mittag.<game>` (`mittag.tichu`, later
  `mittag.rebelprincess`), itself hexagonal.
- Game packages depend only on `mittag.core`; core depends on no game.
  `backend/mittag/src/test/kotlin/mittag/ArchitectureTest.kt` (ArchUnit) enforces this. See [ADR 0003](backend/mittag/docs/adr/0003-game-types-as-modules-behind-plays.md).
- One Flyway folder (`backend/mittag/src/main/resources/db/migration`). Core tables are unprefixed,
  game tables are prefixed by game (`tichu_*`).
- Run locally with `deploy/local/mittag/dev-backend.sh` (`:mittag:bootRun`, http://localhost:8081, its own
  Postgres from `deploy/local/mittag/docker-compose.yml` on port 5433; settings in that folder's `.env`).
- Run the frontend with `pnpm dev:mittag` in `frontend/` (http://localhost:3001). Vite proxies
  `/api` to :8081, so dev is same-origin like production.
- API changes stay backward compatible for one deploy: frontend and backend deploy independently
  ([ADR 0002](backend/mittag/docs/adr/0002-two-containers-one-origin.md)).
- Production (images, env vars, setup checklist, smoke tests, rollback): [`deploy/mittag.md`](deploy/mittag.md).

## Frontend (`frontend/`) — React + Vite + TanStack (pnpm workspace)

```
frontend/
├── apps/<app>/src/      # apps `turnier` and `mittag` share this layout
│   ├── <area>-api/      # one folder per upstream API:
│   │   ├── <area>.repository.ts # calls the API, parses zod, maps DTO→domain
│   │   ├── dtos/              # zod schemas describing the wire format
│   │   └── mappers/          # pure DTO↔domain mapping functions
│   ├── domain/          # plain domain models (framework-free)
│   ├── vocabulary/      # enums / shared value types (incl. backend error codes)
│   ├── features/        # feature folders: components + hooks + queries
│   ├── shared/
│   │   ├── api/         # shared axios client + typed ApiError (ProblemDetail mapping)
│   │   ├── constants/   # centralized query keys and other shared constants
│   │   ├── i18n/        # de/en catalogs + provider
│   │   ├── components/  # cross-cutting components (AppShell)
│   │   └── stores/      # zustand client-state stores
│   ├── routes/          # TanStack Router file-based routes (routeTree.gen.ts is generated)
│   ├── router.ts        # QueryClient + router creation
│   └── main.tsx         # app entry
├── packages/ui/         # reusable component library (Button, Input, ..., team tones) consumed by apps
└── packages/rules/      # Tichu entry shared by the apps: model, schemas, drafts, GameGrid, tichu.* catalogs
```

Conventions:
- **Data flow:** component → TanStack Query hook → repository → `shared/api` axios
  client. The repository is the only place that knows about DTOs; everything above
  it uses domain types. Mappers convert DTO↔domain and are unit-tested in isolation.
- **Transport:** all requests go through the shared axios instance (`withCredentials`,
  so the httpOnly session cookie travels); its interceptor turns every failure into a
  typed `ApiError` carrying the backend's stable `code` (and `field` when anchored).
- **Validation:** zod schemas live next to the DTOs and parse every response, so
  the wire format is validated at the boundary.
- **Server state** lives in TanStack Query (keyed by `shared/constants/query-keys.ts`).
  **Client/UI state** lives in Zustand stores under `shared/stores`.
- **Forms** use react-hook-form + `@hookform/resolvers/zod`.
- **Styling** is Tailwind CSS; shared primitives come from `@tichu/ui`.
- **New `@tichu/ui` primitives** come from the shadcn CLI (`pnpm dlx shadcn@<version> add <name>` in
  `packages/ui`, a release older than the workspace's `minimumReleaseAge`). Then adapt the output:
  import `cn` from `./lib/utils.ts` and drop the `cn` package the CLI adds, use relative `.ts(x)`
  sibling imports, take every visible string (e.g. a close label) as a prop, strip the
  `animate-*` classes (`tw-animate-css` is not installed), run `pnpm format` (oxfmt), and add a
  spec under `src/__tests__`.
- **i18n:** all user-facing strings live in `shared/i18n/catalogs` (de + en);
  hardcoded JSX text is rejected by lint and catalog parity is enforced by a test.
  The admin changelog is exempt (see *Changelog*).
- File naming: `*.component.tsx`, `*.hook.ts`, `*.repository.ts`, `*.mapper.ts`,
  `*.dto.ts`, `*.domain.ts`, `*.store.ts`, tests `*.spec.ts(x)` under `__tests__`.

Run checks:
```bash
cd frontend
pnpm install
pnpm typecheck
pnpm lint
pnpm format:check   # `pnpm format` fixes
pnpm test
```
