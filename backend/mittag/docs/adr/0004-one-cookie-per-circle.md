# 0004 — One Shared Login cookie per Circle, scoped by path

Date: 2026-11-29 · Status: accepted

## Decision

Each Circle's Shared Login session travels in its own cookie. Every such cookie has the
same name, and its `Path` is `/api/circles/<slug>`, so the browser sends a Circle's cookie
only to that Circle's API. One browser can therefore hold several Circles' sessions. Leaving
one Circle clears only its cookie, and rotating a Circle's password revokes only its
sessions. The Owner's Account session is a separate cookie on `Path=/`. A slug is fixed
once the Circle exists, because the cookie path depends on it.

## Considered options

- **One device cookie.** The cookie names a device session, and the server stores which
  Circles that device has unlocked, each with its own expiry. That needs a grants table and
  per-grant expiry logic, plus a cookie that unlocks more as it collects Circles.
- **One cookie name per Circle on `Path=/`** (`mittag_circle_<id>`). Every request would
  carry every Circle's cookie, so the request headers grow with each Circle unlocked.

## Consequences

- Every Circle-scoped endpoint lives under `/api/circles/<slug>/…`; one outside that path
  never sees the Shared Login.
- The server can't tell which Circles a browser has unlocked, so `/` can't list them.
  The table reaches its Circle through the `/c/<slug>` link.
- A slug change would orphan every session of that Circle, which is why slugs are fixed.
