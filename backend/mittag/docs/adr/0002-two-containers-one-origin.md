# 0002 — Two containers behind one origin

Date: 2026-11-26 · Status: accepted

## Decision

Mittag ships as two images: a static frontend served by nginx and a backend jar. They
run as two Coolify applications on the same host, and Traefik routes them by path:
`/api/**` goes to the backend and everything else to nginx. The browser still sees one
origin. Each image is built, tested and auto-deployed by its own workflow, so either half
can be released without the other. Only pushes to `main` are path-filtered; every
PR runs both workflows, so their required checks never stay pending.

## Considered options

- **One image, like turnier (root ADR 0002).** Spring Boot serves the SPA from the
  classpath. That means no routing setup and no deploy skew, but every UI tweak
  rebuilds and redeploys the backend, and the frontend can never be released on its
  own.
- **Two origins (an app host and an API host).** Fully separate, but it brings back
  CORS and cross-site cookies, which one origin avoids.

## Why

Mittag is a template for splitting turnier later (#51). Two containers behind path
routing keep what made one origin attractive (no CORS in production, simple session
cookies, one URL for the circle) while giving each half its own release channel.

## Consequences

- During a backend restart or an unhealthy backend, Traefik drops the `/api` router,
  so `/api/**` reaches nginx. nginx must answer `/api/*` with an error, never with
  `index.html`. Health checks and rolling updates keep that window short.
- The backend's Coolify domain entry uses *Keep paths as-is*, so the backend sees
  `/api/...` unchanged.
- The halves can deploy minutes apart. API changes therefore stay backward compatible
  for one deploy: add first, remove later.
- There are two Coolify applications, two images and two workflows to keep in step.
