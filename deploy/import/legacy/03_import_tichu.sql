-- 03_import_tichu.sql — import the old app's Tichu games: standalone games as finished
-- TICHU Plays with one Game each (play id = game id), and match_series as one TICHU Play
-- per match with a tichu_matches row and one Game per legacy game (ADR 0008). One
-- transaction.
--
-- Run from this directory with:
--   psql -v ON_ERROR_STOP=1 -v circle_slug=<slug> -f 03_import_tichu.sql
-- after 02_import_rebel_princess.sql.
BEGIN;

\i include_params.sql
\i include_legacy_guests.sql
\i include_game_validity.sql
\i include_match_scope.sql

-- Precheck: fresh target — no legacy game or match id already among the plays.
DO $$
DECLARE n int;
BEGIN
    SELECT count(*) INTO n
    FROM plays p
    WHERE p.id IN (SELECT id::text FROM legacy.games)
       OR p.id IN (SELECT id::text FROM legacy.match_series);
    IF n > 0 THEN
        RAISE EXCEPTION '% plays already carry a legacy game/match id — target is not fresh', n;
    END IF;
END $$;

-- Standalone games: play id = game id, finished when recorded.
INSERT INTO plays (id, circle_id, game_type, started_at, last_activity_at, finished_at)
SELECT g.id::text, c.id, 'TICHU', g.timestamp, g.timestamp, g.timestamp
FROM games_valid g
CROSS JOIN circles c
WHERE c.slug = (SELECT circle_slug FROM import_params)
  AND g.match_id IS NULL
  AND g.invalid_reason IS NULL;

-- Matches: one play per match, started at the match's creation, finished at its last game.
INSERT INTO plays (id, circle_id, game_type, started_at, last_activity_at, finished_at)
SELECT m.id::text, c.id, 'TICHU', m.created_at, gt.last_ts, gt.last_ts
FROM matches_final m
CROSS JOIN circles c
JOIN (SELECT match_id, max(timestamp) AS last_ts
      FROM games_valid
      WHERE match_id IS NOT NULL AND invalid_reason IS NULL
      GROUP BY match_id) gt ON gt.match_id = m.id
WHERE c.slug = (SELECT circle_slug FROM import_params);

INSERT INTO tichu_matches (play_id, target, status, winning_side)
SELECT id::text, target_points, new_status, winning_side FROM matches_final;

-- The play line-ups: standalone games seat their own four participants; a match seats
-- its first game's line-up at 0-3 and later substitutes from seat 4 on (ADR 0005).
INSERT INTO play_participants (play_id, seat, player_id, guest_name)
SELECT p.game_id::text,
       p.seat,
       CASE WHEN gu.id IS NULL THEN p.player_id::text END,
       CASE WHEN gu.id IS NOT NULL THEN gu.name END
FROM game_parts p
LEFT JOIN legacy_guests gu ON gu.id = p.player_id
WHERE p.game_id IN (SELECT id FROM games_valid WHERE match_id IS NULL AND invalid_reason IS NULL);

INSERT INTO play_participants (play_id, seat, player_id, guest_name)
SELECT s.play_id::text,
       s.seat,
       CASE WHEN gu.id IS NULL THEN s.player_id::text END,
       CASE WHEN gu.id IS NOT NULL THEN gu.name END
FROM match_play_seats s
LEFT JOIN legacy_guests gu ON gu.id = s.player_id;

-- One game row per valid legacy game still in scope (standalone, or in an imported match).
INSERT INTO tichu_games (id, play_id, game_number, recorded_at, base_score_0, base_score_1, beschiss)
SELECT g.id::text,
       coalesce(g.match_id, g.id)::text,
       coalesce(mgn.game_number, 1),
       g.timestamp,
       g.base_0,
       g.base_1,
       g.beschiss
FROM games_valid g
LEFT JOIN match_game_numbers mgn ON mgn.game_id = g.id
WHERE g.invalid_reason IS NULL
  AND (g.match_id IS NULL OR g.match_id IN (SELECT id FROM matches_final));

-- The seats. On a double win the losing side's positions become NULL (the old app stored
-- 1..4 for everyone; mittag requires the losers to have no position).
INSERT INTO tichu_game_seats (game_id, seat, player_id, guest_name, position, call, bombs)
SELECT p.game_id::text,
       p.seat,
       CASE WHEN gu.id IS NULL THEN p.player_id::text END,
       CASE WHEN gu.id IS NOT NULL THEN gu.name END,
       CASE
           WHEN g.dw_1 OR g.dw_2
               THEN CASE WHEN p.team = (CASE WHEN g.dw_1 THEN 1 ELSE 2 END) THEN p.position ELSE NULL END
           ELSE p.position
       END,
       p.call,
       p.bombs
FROM game_parts p
JOIN games_valid g ON g.id = p.game_id
LEFT JOIN legacy_guests gu ON gu.id = p.player_id
WHERE g.invalid_reason IS NULL
  AND (g.match_id IS NULL OR g.match_id IN (SELECT id FROM matches_final));

-- Report.
SELECT (SELECT count(*) FROM games_valid WHERE match_id IS NULL AND invalid_reason IS NULL) AS standalone_games_imported,
       (SELECT count(*) FROM matches_final) AS matches_imported,
       (SELECT count(*) FROM tichu_games) AS games_imported;

SELECT g.id AS excluded_game, g.invalid_reason
FROM games_valid g
WHERE g.invalid_reason IS NOT NULL
ORDER BY g.id;

SELECT m.id AS skipped_match, m.skip_reason
FROM matches_import m
WHERE m.skip_reason IS NOT NULL
ORDER BY m.id;

SELECT (SELECT count(*) FROM legacy.game_participants gp WHERE gp.game_id IS NULL) AS orphan_participant_rows_ignored;

COMMIT;
