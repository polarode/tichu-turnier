-- 04_validate.sql — validate the import against the legacy data (ADR 0008). Read-only:
-- collects findings into a temp table, prints the report, and raises when any error-level
-- finding exists, so the runner exits non-zero.
--
-- Run from this directory with:
--   psql -v ON_ERROR_STOP=1 -v circle_slug=<slug> -f 04_validate.sql
-- after 03_import_tichu.sql.
BEGIN;

\i include_params.sql
\i include_legacy_guests.sql
\i include_legacy_players_keyed.sql
\i round_card_map.sql
\i include_game_validity.sql
\i include_match_scope.sql
\i include_rp_scope.sql

CREATE TEMP TABLE import_errors (category text, detail text);

-- The target circle id, for brevity.
CREATE TEMP TABLE target AS
SELECT id AS circle_id FROM circles WHERE slug = (SELECT circle_slug FROM import_params);

-- 1. Tichu scores: recompute every imported game's score from its facts the way
--    tichu-core does and compare with the legacy total_score per team.
CREATE TEMP TABLE score_check AS
SELECT tg.id,
       tg.base_score_0
           + (SELECT coalesce(sum(CASE WHEN s.position = 1 AND s.call = 'GRAND' THEN 200
                                      WHEN s.position = 1 AND s.call = 'SMALL' THEN 100
                                      WHEN s.call = 'GRAND' THEN -200
                                      WHEN s.call = 'SMALL' THEN -100
                                      ELSE 0 END), 0)
              FROM tichu_game_seats s WHERE s.game_id = tg.id AND s.seat IN (0, 1))
           + CASE WHEN (SELECT count(*) FROM tichu_game_seats s
                        WHERE s.game_id = tg.id AND s.seat IN (0, 1) AND s.position IN (1, 2)) = 2
                   AND (SELECT count(DISTINCT s.position) FROM tichu_game_seats s
                        WHERE s.game_id = tg.id AND s.seat IN (0, 1)) = 2
                  THEN 200 ELSE 0 END AS score_0,
       tg.base_score_1
           + (SELECT coalesce(sum(CASE WHEN s.position = 1 AND s.call = 'GRAND' THEN 200
                                      WHEN s.position = 1 AND s.call = 'SMALL' THEN 100
                                      WHEN s.call = 'GRAND' THEN -200
                                      WHEN s.call = 'SMALL' THEN -100
                                      ELSE 0 END), 0)
              FROM tichu_game_seats s WHERE s.game_id = tg.id AND s.seat IN (2, 3))
           + CASE WHEN (SELECT count(*) FROM tichu_game_seats s
                        WHERE s.game_id = tg.id AND s.seat IN (2, 3) AND s.position IN (1, 2)) = 2
                   AND (SELECT count(DISTINCT s.position) FROM tichu_game_seats s
                        WHERE s.game_id = tg.id AND s.seat IN (2, 3)) = 2
                  THEN 200 ELSE 0 END AS score_1
FROM tichu_games tg;

INSERT INTO import_errors
SELECT 'tichu score mismatch',
       'game ' || sc.id || ': side 0 computed ' || sc.score_0 || ' vs legacy ' || gs.total_1
                   || ', side 1 computed ' || sc.score_1 || ' vs legacy ' || gs.total_2
FROM score_check sc
JOIN legacy.games g ON g.id::text = sc.id
JOIN LATERAL (SELECT sum(total_score) FILTER (WHERE team = 1) AS total_1,
                     sum(total_score) FILTER (WHERE team = 2) AS total_2
              FROM legacy.game_scores gs WHERE gs.game_id = g.id) gs ON true
WHERE sc.score_0 <> gs.total_1 OR sc.score_1 <> gs.total_2;

-- 2. Game sets: the imported tichu games are exactly the valid legacy games in scope.
INSERT INTO import_errors
SELECT 'tichu game set mismatch', 'imported but not a valid legacy game in scope: ' || tg.id
FROM tichu_games tg
WHERE tg.id IN (SELECT id::text FROM legacy.games)
  AND tg.id NOT IN (SELECT g.id::text FROM games_valid g
                    WHERE g.invalid_reason IS NULL
                      AND (g.match_id IS NULL OR g.match_id::text IN (SELECT id::text FROM matches_final)));

INSERT INTO import_errors
SELECT 'tichu game set mismatch', 'valid legacy game missing from import: ' || g.id
FROM games_valid g
WHERE g.invalid_reason IS NULL
  AND (g.match_id IS NULL OR g.match_id::text IN (SELECT id::text FROM matches_final))
  AND g.id::text NOT IN (SELECT id FROM tichu_games);

-- 3. Plays: standalone games and matches exist as TICHU plays in the target circle.
INSERT INTO import_errors
SELECT 'play missing', 'standalone legacy game has no play: ' || g.id
FROM games_valid g
WHERE g.match_id IS NULL AND g.invalid_reason IS NULL
  AND g.id::text NOT IN (SELECT id FROM plays WHERE game_type = 'TICHU');

INSERT INTO import_errors
SELECT 'play missing', 'imported match has no play: ' || m.id
FROM matches_final m
WHERE m.id::text NOT IN (SELECT id FROM plays WHERE game_type = 'TICHU');

INSERT INTO import_errors
SELECT 'play circle wrong', 'play ' || p.id || ' is not in the target circle'
FROM plays p
WHERE p.id IN (SELECT id::text FROM legacy.games UNION SELECT id::text FROM legacy.rp_games
               UNION SELECT id::text FROM legacy.match_series)
  AND p.circle_id <> (SELECT circle_id FROM target);

-- 4. Matches: tichu_matches rows match the expected set; game numbers are 1..n.
INSERT INTO import_errors
SELECT 'match row missing', 'match ' || m.id || ' has no tichu_matches row'
FROM matches_final m
WHERE m.id::text NOT IN (SELECT play_id FROM tichu_matches);

INSERT INTO import_errors
SELECT 'match status', 'match ' || tm.play_id || ' is ' || tm.status
       || ' but legacy says ' || mi.status || ' / winning_team ' || coalesce(mi.winning_team::text, '<null>')
FROM tichu_matches tm
JOIN matches_final mf ON mf.id::text = tm.play_id
JOIN legacy.match_series mi ON mi.id::text = tm.play_id
WHERE tm.status <> mf.new_status OR tm.winning_side IS DISTINCT FROM mf.winning_side;

INSERT INTO import_errors
SELECT 'match game numbers', 'match play ' || tg.play_id || ' has non-contiguous game numbers'
FROM tichu_games tg
WHERE tg.play_id IN (SELECT play_id FROM tichu_matches)
GROUP BY tg.play_id
HAVING min(game_number) <> 1 OR max(game_number) <> count(*) OR count(DISTINCT game_number) <> count(*);

-- 5. Seats: every tichu game has exactly 4 seats; every play has participants.
INSERT INTO import_errors
SELECT 'seat count', 'game ' || tg.id || ' has ' || count(s.seat) || ' seats'
FROM tichu_games tg
LEFT JOIN tichu_game_seats s ON s.game_id = tg.id
GROUP BY tg.id
HAVING count(s.seat) <> 4;

INSERT INTO import_errors
SELECT 'play without participants', 'play ' || p.id
FROM plays p
WHERE p.id IN (SELECT id::text FROM legacy.games UNION SELECT id::text FROM legacy.rp_games
               UNION SELECT id::text FROM legacy.match_series)
  AND NOT EXISTS (SELECT 1 FROM play_participants pp WHERE pp.play_id = p.id);

-- 6. Rebel Princess: play and round sets, contiguous round numbers, proposal sums.
INSERT INTO import_errors
SELECT 'rp play missing', 'legacy rp_game has no play: ' || g.id
FROM rp_games_import g
WHERE g.id::text NOT IN (SELECT id FROM plays WHERE game_type = 'REBEL_PRINCESS');

-- (No reverse check for RP plays: plays recorded natively in the new app before the
-- import are legitimate and are not legacy rp_games.)

INSERT INTO import_errors
SELECT 'rp round count', 'play ' || ex.game_id || ': expected ' || ex.expected || ' rounds, found ' || r.found
FROM (SELECT game_id, count(*) AS expected
      FROM rp_rounds_import GROUP BY game_id) ex
JOIN LATERAL (SELECT count(*) AS found FROM rebel_princess_rounds rr
              WHERE rr.play_id = ex.game_id::text) r ON true
WHERE r.found <> ex.expected;

INSERT INTO import_errors
SELECT 'rp round numbers', 'play ' || rr.play_id || ' has non-contiguous round numbers'
FROM rebel_princess_rounds rr
WHERE rr.play_id IN (SELECT id::text FROM rp_games_import)
GROUP BY rr.play_id
HAVING min(round_number) <> 1 OR max(round_number) <> count(*) OR count(DISTINCT round_number) <> count(*);

INSERT INTO import_errors
SELECT 'rp proposals sum', 'play ' || ri.game_id || ' round ' || ri.id || ': sum differs from legacy'
FROM rp_rounds_import ri
JOIN LATERAL (SELECT coalesce(sum(rrp.points), 0) AS legacy_sum
              FROM legacy.rp_round_participants rrp WHERE rrp.round_id = ri.id) l ON true
JOIN LATERAL (SELECT coalesce(sum(s.proposals), 0) AS new_sum
              FROM rebel_princess_round_seats s WHERE s.round_id = ri.id::text) n ON true
WHERE l.legacy_sum <> n.new_sum;

INSERT INTO import_errors
SELECT 'rp round card', 'round ' || rr.id || ' has card ' || rr.round_card || ' which is not a mapped RoundCard key'
FROM rebel_princess_rounds rr
WHERE rr.round_card NOT IN (SELECT card FROM round_card_map WHERE NOT excluded);

-- 7. Players and guests.
INSERT INTO import_errors
SELECT 'legacy player missing', 'legacy player ' || l.id || ' (' || l.name || ') is not a mittag player'
FROM legacy_players_keyed l
WHERE l.id NOT IN (SELECT id FROM legacy_guests)
  AND l.id::text NOT IN (SELECT id FROM players);

INSERT INTO import_errors
SELECT 'membership missing', 'player ' || l.id || ' (' || l.name || ') has no membership in the target circle'
FROM legacy_players_keyed l
WHERE l.id NOT IN (SELECT id FROM legacy_guests)
  AND l.id::text NOT IN (SELECT cm.player_id FROM circle_memberships cm WHERE cm.circle_id = (SELECT circle_id FROM target));

INSERT INTO import_errors
SELECT 'guest named like a player', 'guest name ''' || pp.guest_name || ''' collides with a player of the circle in play ' || pp.play_id
FROM play_participants pp
JOIN players p ON p.name_key = lower(pp.guest_name)
JOIN circle_memberships cm ON cm.player_id = p.id AND cm.circle_id = (SELECT circle_id FROM target)
WHERE pp.guest_name IS NOT NULL
  AND pp.play_id IN (SELECT id FROM plays WHERE circle_id = (SELECT circle_id FROM target));

INSERT INTO import_errors
SELECT 'duplicate guest name in play', 'guest name ''' || pp.guest_name || ''' twice in play ' || pp.play_id
FROM play_participants pp
WHERE pp.guest_name IS NOT NULL
GROUP BY pp.play_id, pp.guest_name
HAVING count(*) > 1;

-- Report.
SELECT count(*) AS error_findings FROM import_errors;
SELECT * FROM import_errors ORDER BY category, detail;

SELECT (SELECT count(*) FROM plays WHERE game_type = 'REBEL_PRINCESS' AND circle_id = (SELECT circle_id FROM target)) AS rp_plays,
       (SELECT count(*) FROM rebel_princess_rounds) AS rp_rounds,
       (SELECT count(*) FROM plays WHERE game_type = 'TICHU' AND circle_id = (SELECT circle_id FROM target)) AS tichu_plays,
       (SELECT count(*) FROM tichu_games) AS tichu_games,
       (SELECT count(*) FROM tichu_matches) AS tichu_matches,
       (SELECT count(*) FROM players) AS players;

DO $$
DECLARE n int;
BEGIN
    SELECT count(*) INTO n FROM import_errors;
    IF n > 0 THEN
        RAISE EXCEPTION 'validation failed with % findings (see the report above)', n;
    END IF;
END $$;

COMMIT;
