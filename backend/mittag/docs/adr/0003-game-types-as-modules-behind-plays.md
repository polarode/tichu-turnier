# 0003 — Game Types as modules behind a shared Play index

Date: 2026-11-27 · Status: accepted

## Decision

Each Game Type (Tichu now, Rebel Princess later) is its own module with its own
tables, API, entry UI, history and statistics. The modules share a core: Circles,
Players, Guests, Accounts, the Shared Login and Corrections. The core also holds a thin
index of Plays: one row per recorded game of any Game Type, with its Circle, Game Type,
start time and participants (Player or Guest). A Game Type's own record points to its
Play.

In code, the backend is one module, `backend/mittag`. It has the packages
`mittag.core`, `mittag.tichu` and later `mittag.rebelprincess`, each hexagonal inside.
Game packages depend only on core, core depends on no game, and an architecture test
enforces this. The frontend has one folder per Game Type under `features/games/<type>`.
Each folder exports a descriptor, and the core screens are built from a static `GAMES`
list.

## Considered options

- **A generic game table.** One `game` table holds a type and JSON facts, and each
  type plugs in its own scoring and validation. There would be one history and one
  API, but Tichu would lose typed columns and database constraints. Rebel Princess
  shares almost nothing with Tichu (3–6 players, no teams, Rounds with modifiers,
  lowest total wins), so the common shape would be mostly empty.
- **Modules without a Play index.** Simpler still, but a cross-game feed, "last
  played" and "how often with whom" would need joins across every module.
- **A Gradle module per Game Type.** The compiler would enforce the boundaries, but
  it costs extra build files and per-module Flyway locations for one deployable.

## Why

The Game Types differ in shape, so each keeps a model that fits its own rules. The
things that really are common (people, Circles, who played when) live once, in the
core. Adding a Game Type means adding a module, not reshaping existing ones.

## Consequences

- A Play exists from the moment it starts and may stay in progress (a Rebel Princess
  Game gains Rounds). Each Game Type decides when its Play is finished.
- Matches, Sides and Targets are Tichu-only. A future game that needs series defines
  its own.
- Statistics belong to each Game Type. The core offers only facts derived from Plays.
  Guests are excluded everywhere.
- A Game Type module must write its Play in the same transaction as its own record,
  so the index never drifts from the modules.
- The Tichu MVP already builds the core and the Play index, with Tichu as the only
  module.
