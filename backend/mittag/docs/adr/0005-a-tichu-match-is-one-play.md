# 0005 — A Tichu Match is one Play

Date: 2026-12-01 · Status: accepted

## Decision

A Tichu Play is either a Standalone Game or a whole Match. A Standalone Game is a Play
with one Game, finished when it is recorded. A Match is a Play that stays in progress
while it gains Games, until it ends Won, as a Draw or Abandoned.

Tichu stores its Games under the Play: each Game has its own id, its number within the
Play and its own line-up. A Game's seats name the Player or Guest directly, because a
substitute changes the line-up between Games of one Match. The Play's participants are
everyone who played in it. Seats 0–3 are the first Game's line-up, and later
substitutes follow from seat 4 on.

## Considered options

- **Each Game a Play, a Match groups them.** Every deal stays its own Play, and a
  Tichu table links Games to a Match. Home's "last 5 Plays" would then have to merge a
  Match's Games into one row. The last 5 Plays could also all be Games of one Match, so
  the list would show a single row. Rematch, history and the cross-game feed would each
  need to know about Tichu's grouping.

## Why

ADR 0003 already lets a Play stay in progress while more is added to it, and lets each
Game Type decide when its Play is finished. A Match fits that shape exactly. The core
index then stays one row per thing people played. Home, the feed and corrections can
treat a Match as one Play without knowing what a Match is.

## Consequences

- V7 gives `tichu_games` its own id and a game number, and moves the seats onto the
  Game with a direct Player or Guest reference.
- The core `plays` table gains a last-activity time, which a Game Type bumps when a
  Play gains content, and a finished time, which a Game Type sets when its Play ends and
  clears on a reopen. Home lists finished Plays by last activity and pins the unfinished
  ones, without knowing what a Match is.
- Rematch after a Match reseats its first Game's line-up (Play seats 0–3).
- The glossary's **Game** is one deal, with its own line-up. A Standalone Game is a
  Play on its own, and a Game within a Match belongs to the Match's Play.
- Abandoning a Match before its first Game deletes its Play: nothing was
  played (as Rebel Princess's empty Play, #222).
