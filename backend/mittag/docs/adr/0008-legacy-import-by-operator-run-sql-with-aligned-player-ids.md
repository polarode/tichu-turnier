# 0008 — The legacy score-tracker's history is imported by operator-run SQL, with Player ids aligned to the old uuids

Date: 2026-12-10 · Status: accepted

## Decision

The old tichu-score-tracker app (Supabase) holds the group's history; mittag replaces it.
That history is imported by operator-run SQL scripts kept in `deploy/import/legacy/` —
not through the app's API, and not as a Flyway migration. The old tables are first
restored into a `legacy` schema of the target database; then each phase runs as one
`psql` transaction: align Player ids, import Rebel Princess Plays, import Tichu
Standalone Games and Matches, validate. The target Circle is a script parameter
(`:circle_slug`). The import is rehearsed locally first against a docker restore of the
production dump and only then run against production, after a fresh backup.

**Alignment.** Every mittag Player whose normalized name (`name_key`) matches a legacy
`players` row takes that row's uuid as its id, rewriting the three referencing tables
(`circle_memberships`, `play_participants`, `tichu_game_seats`) in the same transaction.
A precheck aborts unless the name match is one-to-one in both directions. Legacy players
not yet in mittag are inserted with their old uuid, name and `created_at`, plus a
membership in the target Circle. Legacy players named like `Gast 1`, `Gast 2`, …
(pattern `^Gast [0-9]+$`) are never Players: the seats they held become Guests under that
exact name.

**Row mapping.** Imported rows keep their legacy uuids as ids (plays, Tichu Games,
Rounds). A standalone legacy game becomes a finished TICHU Play with one Game (play id
= game id, as the V6 migration did for existing Games); a legacy `match_series` becomes
one TICHU Play with a `tichu_matches` row and one Game per legacy game, numbered by
timestamp. The old `game_scores.score` is the base score — scores are derived, never
stored; the old `total_score` is only re-derived and compared during validation. A
double win nulls the losing side's positions. Match status: `completed` with
`winning_team` → WON (side = team−1); `completed` without one → DRAW on a computed tie
at/above the target, else ABANDONED; `active` → ABANDONED, finished at its last game's
time; matches with no games are skipped and reported. Rebel Princess Plays import as
FINISHED at the game's timestamp, rounds in insertion order, letters mapped onto Round
Card keys (ADR 0006) with `-`/NULL → ONCE_UPON_A_TIME; team-mode cards (`en`–`es`, not
in the catalogue, ADR 0007) are excluded round-by-round and reported; `points` becomes
`proposals`, `princess` stays NULL, `beschiss` is false. No dedup: a game was recorded
in either app, never both.

## Considered options

- **A Flyway migration (V10)** — rejected: Flyway runs at app boot, but the `legacy`
  schema must be in the database before the import runs; on prod that ordering is
  fragile and a failed half-run hard to see. Operator-run scripts make each phase
  explicit and reviewable, and each wraps in a single transaction.
- **Keep mittag's Player ids and translate old→new by name during the import** —
  rejected: rewriting the ids makes the legacy uuid the one canonical Player id across
  both apps and keeps the import SQL free of name joins. The rewrite is guarded by the
  one-to-one precheck and rehearsed on the local prod copy first.
- **Import through the app's API** — rejected: the use cases stamp `now()` and validate
  at entry time; history must land with its original timestamps.

## Why

History is data, not behavior: it must land with its original ids, timestamps and
line-ups, in one shot, and be verifiable against the old database. SQL against a
`legacy` schema is the only path that offers all three.

## Consequences

- mittag's Player ids are the old score-tracker's uuids — hard to reverse, deliberately:
  any future import or cross-check against the old db joins directly.
- All imported Plays sit in the one target Circle, including the games of the other
  group sharing the old app (~5%); moving individual Plays to another Circle is a later
  feature, not part of the import.
- Guests appear under their old placeholder names ("Gast 1", "Gast 2"); who really sat
  there is unknowable.
- Scores are never imported: validation recomputes each Game's score from base scores,
  calls and double win and requires equality with the old `total_score`, so a mapping
  mistake aborts the transaction instead of silently corrupting standings.
- Team-mode Rounds (old `en`–`es`) are not imported; they can be imported later if team
  mode is ever built (ADR 0007), or stay ignored.
