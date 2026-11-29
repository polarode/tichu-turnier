# Mittag production deploy

Mittag runs as two containers behind one origin (ADR 0002,
[`backend/mittag/docs/adr/0002-two-containers-one-origin.md`](../backend/mittag/docs/adr/0002-two-containers-one-origin.md)):
a static frontend served by nginx and the backend jar. They are two Coolify
applications on the same host; Traefik sends `/api/**` to the backend and
everything else to nginx. The host is `mittag.<domain>`.

Images (public GHCR packages):

- `ghcr.io/polarode/tichu-turnier/mittag-backend` and
  `ghcr.io/polarode/tichu-turnier/mittag-frontend`, tagged `sha-<git-sha>`
  (immutable) and `latest`.
- Built by [`mittag-backend-image.yml`](../.github/workflows/mittag-backend-image.yml)
  and [`mittag-frontend-image.yml`](../.github/workflows/mittag-frontend-image.yml).
  Every PR builds and checks, without pushing. A push to `main` that touches the
  image's paths builds, checks and pushes.
- The backend container listens on 8080 (`EXPOSE`, `PORT`); the frontend's nginx
  on 80. Both images declare a Docker `HEALTHCHECK`.

## Environment variables

Backend only: the frontend needs none. Secrets live only in Coolify.

| Variable | Purpose |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod`, required. Without it the app silently runs on 8081 against localhost. |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<postgres-host>:5432/mittag` |
| `SPRING_DATASOURCE_USERNAME` | `mittag` |
| `SPRING_DATASOURCE_PASSWORD` | The generated role password (checklist row 4). |
| `SPRING_FLYWAY_URL` | Same URL as the datasource. Required: the app fails fast at boot without it. |
| `SPRING_FLYWAY_USERNAME` / `SPRING_FLYWAY_PASSWORD` | Optional. They default to the datasource credentials. |
| `OWNER_EMAIL` / `OWNER_PASSWORD_HASH` | The Owner, provisioned at startup; leave both unset to skip it. The hash is bcrypt, never plaintext: `htpasswd -bnBC 10 "" '<password>' \| sed 's/^://' \| tr -d '\n'`. Enter it with single `$` and mark the variable literal in Coolify, so no `$` is interpolated; a malformed hash fails startup. A new value converges on the next deploy, which is how the password is rotated. |
| `PORT` | Optional. Default `8080`. |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=75` |

## Production setup checklist

Run through this once, in order, and record the results here.

| # | Check | How | Result |
| --- | --- | --- | --- |
| 1 | Both images exist | Each image's first green run on `main` creates its GHCR package. A workflow runs only when a push touches its paths, so check each one's latest run on `main` (`gh run list --workflow mittag-backend-image.yml --branch main`, the same for `mittag-frontend-image.yml`). || ✅ 2026-11-29, both green on `483a08a` |
| 2 | GHCR packages are public | Set `tichu-turnier/mittag-backend` and `tichu-turnier/mittag-frontend` to public under each package's settings. Coolify pulls without credentials. || ✅ 2026-11-29 |
| 3 | DNS and TLS | A record `mittag.<domain>` → VPS IP (`dig +short mittag.<domain> A`). Coolify issues the Let's Encrypt certificate (ports 80 and 443 reachable). || ✅ 2026-11-29 |
| 4 | Role and database exist, PUBLIC has no CONNECT | `docker exec -it <postgres-container> psql -U <admin-user> -d postgres`, then `CREATE ROLE mittag LOGIN PASSWORD '<generated>';`, `CREATE DATABASE mittag OWNER mittag;`, `REVOKE CONNECT, TEMPORARY ON DATABASE mittag FROM PUBLIC;`. Generate the password with `openssl rand -base64 32`. The owner keeps CONNECT. || ✅ 2026-11-29 |
| 5 | Turnier's role is not a superuser | `\du` in the same psql session: turnier's role must not show `Superuser`. A superuser bypasses the REVOKE. If it does, file an issue for the isolation gap, link it here and don't fix it in this checklist. || ❌ turnier connects as `postgres` (Superuser): isolation gap [#207](https://github.com/polarode/tichu-turnier/issues/207) |
| 6 | `mittag` is backed up | Add `mittag` to Coolify's **Databases to back up** on the Postgres resource (see [operations: Postgres backups](../docs/operations.md#postgres-backups)). || ✅ 2026-11-29, `tichu_turnier,mittag` |
| 7 | Frontend app runs | Coolify: new app `mittag-frontend`, image `ghcr.io/polarode/tichu-turnier/mittag-frontend:latest`, domain `https://mittag.<domain>`, port `80`, health check `GET /`. || ✅ 2026-11-29 |
| 8 | Backend app runs | Coolify: new app `mittag-backend`, image `ghcr.io/polarode/tichu-turnier/mittag-backend:latest`, domain `https://mittag.<domain>/api` with *Keep paths as-is* (otherwise Coolify strips `/api`), port `8080`, health check `GET /api/health`, environment variables from the table above. || ✅ 2026-11-29 |
| 9 | Memory limits | `mittag-backend`: memory limit 512 MB. Also check turnier's app for a limit and record the result here. The repo records none, so read it in the Coolify UI. || ✅ 2026-11-29, 512 MB; turnier had none, now 512 MB too |
| 10 | No custom labels | Neither app has custom Traefik labels; routing comes from the two domains above. || ✅ 2026-11-29 |
| 11 | Auto-deploy | Both apps are in the `TARGETS` of the VPS cron job ([deploy/README.md: Auto-deploy](./README.md#auto-deploy)); a push to `main` that changes an image redeploys that app within 5 minutes of the image run (`journalctl -t redeploy-on-new-image`). || |
| 12 | Required checks | In the `main` ruleset, add the required checks `Build (and push on main) mittag backend image` and `Build (and push on main) mittag frontend image`. || ✅ 2026-11-29 |

## Smoke tests

| # | Check | How | Result |
| --- | --- | --- | --- |
| 1 | `/` serves the shell | `curl -sI https://mittag.<domain>/` → `200`, `content-type: text/html`, `cache-control: no-cache` || ✅ 2026-11-29 |
| 2 | An unknown SPA path serves the shell too | `curl -sI https://mittag.<domain>/some/route` → `200`, `text/html` || ✅ 2026-11-29 |
| 3 | Backend is up | `curl -s https://mittag.<domain>/api/health` → `{"status":"UP"...}` || ✅ 2026-11-29 |
| 4 | Unknown API path is 404 | `curl -s -o /dev/null -w '%{http_code}\n' https://mittag.<domain>/api/nope` → `404` (status only) || ✅ 2026-11-29 |
| 5 | Hashed assets are cached forever | `curl -sI https://mittag.<domain>/assets/<name>.js`, with `<name>` taken from the shell: `curl -s https://mittag.<domain>/ \| grep -o '/assets/[^"]*\.js' \| head -n 1` → `cache-control: max-age=31536000, immutable` || ✅ 2026-11-29 |

## Rollback

Each app rolls back on its own:

1. In Coolify, set the app's image tag to a previous `sha-<git-sha>`.
2. Redeploy that app.
3. Run the smoke tests.
4. Set the tag back to `latest` afterwards. Otherwise auto-deploy stays off.

Flyway migrations don't roll back, so a schema change must stay compatible with
the previous image for one deploy. The API follows the same add-first,
remove-later rule ([AGENTS.md](../AGENTS.md), Mittag section).

## Health check

- Backend: `GET /api/health`, not turnier's `/health`. It includes a database
  check, so an unreachable database yields 503. Details stay hidden.
- Frontend: `GET /`.

## See also

- [`docs/operations.md`](../docs/operations.md): backups, restore drill, credential rotation, patching.
- [`deploy/README.md`](./README.md): turnier's production deploy.
