-- 02_import_rebel_princess.sql — import the old app's rp_games as FINISHED Rebel
-- Princess Plays (ADR 0008). One transaction.
--
-- Run from this directory with:
--   psql -v ON_ERROR_STOP=1 -v circle_slug=<slug> -f 02_import_rebel_princess.sql
-- after 01_align_player_ids.sql. No dedup: a game was recorded in either app, never both.
BEGIN;

\i include_params.sql
\i include_legacy_guests.sql
\i round_card_map.sql
\i include_rp_scope.sql

-- Precheck: fresh target — no legacy rp_game id already among the plays.
DO $$
DECLARE n int;
BEGIN
    SELECT count(*) INTO n FROM plays p JOIN legacy.rp_games g ON g.id::text = p.id;
    IF n > 0 THEN
        RAISE EXCEPTION '% plays already carry a legacy rp_game id — target is not fresh', n;
    END IF;
END $$;

INSERT INTO plays (id, circle_id, game_type, started_at, last_activity_at, finished_at)
SELECT g.id::text, c.id, 'REBEL_PRINCESS', g.timestamp, g.timestamp, g.timestamp
FROM rp_games_import g
CROSS JOIN circles c
WHERE c.slug = (SELECT circle_slug FROM import_params);

INSERT INTO rebel_princess_plays (play_id, status)
SELECT id::text, 'FINISHED' FROM rp_games_import;

INSERT INTO play_participants (play_id, seat, player_id, guest_name)
SELECT s.game_id::text,
       s.seat,
       CASE WHEN gu.id IS NULL THEN s.player_id::text END,
       CASE WHEN gu.id IS NOT NULL THEN gu.name END
FROM rp_seats s
LEFT JOIN legacy_guests gu ON gu.id = s.player_id;

INSERT INTO rebel_princess_rounds (id, play_id, round_number, round_card, recorded_at, beschiss)
SELECT r.id::text, r.game_id::text, r.round_number, r.card, g.timestamp, false
FROM rp_rounds_import r
JOIN rp_games_import g ON g.id = r.game_id;

-- The old db has no round timestamps: every round takes the game's timestamp. The old
-- princess column was never written by the app; NULL points count as 0 proposals.
INSERT INTO rebel_princess_round_seats (round_id, play_id, play_seat, proposals, princess)
SELECT rrp.round_id::text,
       r.game_id::text,
       s.seat,
       coalesce(rrp.points, 0),
       NULL
FROM legacy.rp_round_participants rrp
JOIN rp_rounds_import r ON r.id = rrp.round_id
JOIN rp_seats s ON s.game_id = r.game_id AND s.player_id = rrp.player_id;

-- Report.
SELECT (SELECT count(*) FROM rp_games_import) AS rp_plays_imported;

SELECT g.id AS skipped_rp_game_no_rounds
FROM legacy.rp_games g
WHERE g.id NOT IN (SELECT id FROM rp_games_import)
ORDER BY g.id;

SELECT r.game_id AS play, r.id AS round, r.modifier, r.reason AS excluded_because
FROM rp_rounds_all r
WHERE r.excluded
ORDER BY r.game_id, r.id;

SELECT (SELECT count(*) FROM legacy.rp_round_participants rrp WHERE rrp.round_id IS NULL) AS orphan_participant_rows_ignored,
       (SELECT count(*) FROM legacy.rp_round_participants rrp WHERE rrp.points IS NULL) AS null_points_counted_as_0,
       (SELECT count(*) FROM legacy.rp_round_participants rrp WHERE rrp.princess IS NOT NULL) AS princess_values_dropped;

COMMIT;
