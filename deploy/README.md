# Single-origin deploy image

One Docker image serves the built SPA and the backend API from a single origin
(ADR 0002). The SPA and the boot jar are built first, outside Docker; the image
(`backend/turnier/Dockerfile`) only adds the jar to a JRE. From the repository root:

```bash
(cd frontend && pnpm install --frozen-lockfile && VITE_API_URL=/ pnpm --filter @tichu/turnier build)
(cd backend && ./gradlew :turnier:build -PspaDist=../frontend/apps/turnier/dist)
docker build -t tichu-turnier backend/turnier
```

`-PspaDist` replaces the placeholder under `static/` with the SPA bundle; without it
the jar carries only the placeholder page. Add `-x test` to skip the tests locally.

## Run it locally

The backend needs a PostgreSQL database. Point it at any Postgres via
`SPRING_DATASOURCE_URL`, or spin one up with the local compose file first:

```bash
docker compose -f deploy/local/turnier/docker-compose.yml up -d postgres

docker run --rm -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/tichu_turnier \
  -e SPRING_DATASOURCE_USERNAME=tichu \
  -e SPRING_DATASOURCE_PASSWORD=tichu \
  -e APP_FRONTEND_URL=http://localhost:8080 \
  tichu-turnier
```

Then open <http://localhost:8080> — the SPA, the API (`/api/**`), and the health
endpoint all live on that one origin.

Day-to-day operation of the production deploy (logs, backups, restore drills,
credential rotation, patching) is covered by the
[operations runbook](../docs/operations.md).

> `host.docker.internal` is how the container reaches a Postgres running on the
> host (Docker Desktop; on Linux add `--add-host=host.docker.internal:host-gateway`).
> Alternatively run the image inside the compose network so it can talk to
> `postgres:5432`.

## Environment variables

| Variable | Purpose |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | Set to `prod` in production — the prod profile turns on Flyway, `ddl-auto: validate` and the fail-fast `SPRING_FLYWAY_URL` check. Unset, the app silently runs the `default` profile. |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | Postgres connection (required). |
| `SPRING_FLYWAY_URL` / `_USERNAME` / `_PASSWORD` | Flyway's own connection (required in the `prod` profile, no default). With the on-VPS Postgres there is no pooler, so both URLs are the same; see the topology section below. Credentials default to the datasource's and are usually omitted. |
| `APP_FRONTEND_URL` | Public origin of the app. Base for absolute invite links and the CORS allowed origin — with a single origin it must be the URL users browse to (e.g. `https://tichu.example.com`). |
| `OWNER_EMAIL` / `OWNER_PASSWORD_HASH` | First platform owner, provisioned idempotently at startup. `OWNER_PASSWORD_HASH` is a bcrypt hash, never plaintext. Leave both unset to skip provisioning. |
| `APP_AUTH_SESSION_COOKIE_SECURE` | Cookies are `Secure` by default. Only set this to `false` for plain-HTTP testing against a non-localhost host; production over HTTPS needs no variable at all. |

## Health check

`GET /health` answers unauthenticated with `{"status":"UP"}`; it includes a
database check, so an unreachable database yields 503 (readiness semantics).

## Production (own VPS: Coolify + GHCR + on-VPS Postgres + HTTPS)

Production runs the single-origin image on the operator's own VPS
(1 vCPU, 2 GB RAM, 60 GB disk), orchestrated by Coolify (#49), named and
secured with a subdomain + Let's Encrypt (#50).

Topology:

- **Image**: CI (`.github/workflows/deploy-image.yml`) builds the SPA and the
  jar (running the backend tests), then the image from `backend/turnier/Dockerfile`.
  Every PR builds it without pushing. A push to `main` that touches turnier's paths
  builds it and pushes it to the **public** GHCR package
  `ghcr.io/polarode/tichu-turnier`, tagged `sha-<git-sha>` (immutable) and
  `latest`. No secrets are baked in (#43).
- **Registry → VPS**: the image is public, so the VPS pulls it without any
  registry credentials. Coolify does not watch GHCR itself: a cron job on the
  VPS redeploys when `latest` changes (see [Auto-deploy](#auto-deploy)).
- **Database**: Postgres runs on the VPS as a Coolify-managed container with a
  persistent Docker volume.
- **Flyway note**: with the on-VPS Postgres there is no pooler, so
  `SPRING_FLYWAY_URL` and `SPRING_DATASOURCE_URL` point at the *same*
  host:port/db. The strict fail-fast requirement for `SPRING_FLYWAY_URL` in the
  `prod` profile stays (#44) — set both, always.
- **DNS & TLS**: a subdomain under the operator's own domain has an A record
  pointing at the VPS IP. Coolify's built-in proxy (Traefik) terminates TLS with
  a free, auto-renewed Let's Encrypt certificate (HTTP-01 challenge — ports 80
  and 443 must be reachable); HTTP redirects to HTTPS. There is no paid SSL
  anywhere.
- **Cookies**: behind the TLS-terminating proxy, `server.forward-headers-strategy`
  makes the app see the real scheme, and prod cookies are `Secure` by default —
  no override needed in production (`APP_AUTH_SESSION_COOKIE_SECURE` exists only
  as an escape hatch for plain-HTTP testing).
- **Memory**: the box has a 2 GB swapfile as insurance; the JVM gets
  `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75`.

Provisioning is a human-only procedure (SSH, dashboard clicks); the
`deploy/provision-vps.sh` wizard walks through it step by step — including the
DNS A record, the Coolify domain + Let's Encrypt setup, and the teardown of the
old Render/Neon deploy — and captures the values.

## Auto-deploy

Coolify does not notice a new image on GHCR, and the dashboard port (8000) is
locked to the operator's IP, so neither GitHub webhooks nor a CI step can reach
it. Instead, [`redeploy-on-new-image.sh`](./redeploy-on-new-image.sh) runs on
the VPS every 5 minutes. It reads the digest of each image's `latest` tag from
GHCR and, when it changed, calls Coolify's deploy API on `127.0.0.1:8000`.
It covers turnier and both mittag apps.

Set it up once, as root on the VPS:

1. In Coolify, enable the API (Settings → Advanced → API Access) and create an
   API token with the `deploy` permission (Keys & Tokens → API Tokens). If
   *Allowed IPs* is set, add the IPv6 address among the `coolify` Docker
   network's gateways
   (`docker network inspect coolify -f '{{range .IPAM.Config}}{{.Gateway}} {{end}}'`).
   Docker forwards the call to `127.0.0.1:8000` into
   the dual-stack network over IPv6, so Coolify sees it coming from there, not
   from `127.0.0.1` or the IPv4 gateway, and otherwise answers
   `403 You are not allowed to access the API.` To check the address it sees:
   `tcpdump -ni any 'tcp port 8080 and not host <your-ip>'` while calling the API.
2. Note each app's resource UUID (the last part of its URL in the dashboard).
3. Install the script and its config:

   ```bash
   install -m 755 redeploy-on-new-image.sh /usr/local/bin/redeploy-on-new-image
   install -m 600 /dev/null /etc/redeploy-on-new-image.conf
   cat >/etc/redeploy-on-new-image.conf <<'CONF'
   COOLIFY_URL=http://127.0.0.1:8000
   COOLIFY_TOKEN=<token>
   TARGETS=(
     "polarode/tichu-turnier:latest <turnier-uuid>"
     "polarode/tichu-turnier/mittag-backend:latest <mittag-backend-uuid>"
     "polarode/tichu-turnier/mittag-frontend:latest <mittag-frontend-uuid>"
   )
   CONF
   ```

4. Run it once by hand: `redeploy-on-new-image`. The first run only records
   the current digests and deploys nothing.
5. Add the cron entry (`flock` skips a run while the previous one is busy):

   ```bash
   echo '*/5 * * * * root flock -n /run/redeploy-on-new-image.lock /usr/local/bin/redeploy-on-new-image 2>&1 | logger -t redeploy-on-new-image' \
     >/etc/cron.d/redeploy-on-new-image
   ```

Its output goes to the journal: `journalctl -t redeploy-on-new-image`. A failed
deploy call keeps the old digest, so the next run retries.

## Production verification checklist

Run through this after a deploy — record the results here; a summary
goes into the closing comment of the deploy issue.

| # | Check | How | Result |
| --- | --- | --- | --- |
| 1 | First boot applies all Flyway migrations on the empty DB | Coolify deploy log shows `Migrating schema …` with no errors | |
| 2 | `ddl-auto: validate` passes | No `Schema-validation` errors in the boot log on every subsequent boot | |
| 3 | Subdomain resolves to the VPS and serves the app | `dig +short <subdomain> A` → VPS IP; open `https://<subdomain>` — the SPA loads | |
| 4 | HTTPS with valid Let's Encrypt certificate | Browser shows a trusted certificate; `curl -I http://<subdomain>` redirects to HTTPS | |
| 5 | `APP_FRONTEND_URL` is the HTTPS origin | Invite links are absolute HTTPS URLs; CORS accepts the HTTPS origin | |
| 6 | Owner login sets a `Secure` cookie over HTTPS | Log in at `/admin`; devtools → cookie has the `Secure` flag | |
| 7 | Data survives a restart | Create some data, then restart the container in Coolify; data is still there | |
| 8 | Data survives a redeploy | Push a commit to `main` (auto-deploy); data is still there | |
| 9 | CI image pipeline works | Push to `main` → new `sha-<sha>` + `latest` on GHCR → Coolify redeploys | |
| 10 | `/health` is UP | `curl https://<subdomain>/health` → `{"status":"UP"}` | |
| 11 | Unknown API path stays JSON | `curl https://<subdomain>/api/nonexistent` → JSON ProblemDetail 404, not HTML | |

## What the image contains

- A bare JRE (`eclipse-temurin:21-jre-alpine`) running the boot jar as the non-root
  user `app`. The jar holds the SPA bundle (built with `VITE_API_URL=/`) under
  `static/`.
- No secrets are baked in: everything sensitive is runtime configuration.
- Local development does not use the image: compose runs Postgres and the frontend
  dev server, and `deploy/local/turnier/dev-backend.sh` runs the backend on the host.
