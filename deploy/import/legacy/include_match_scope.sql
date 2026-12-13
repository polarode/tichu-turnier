-- include_match_scope.sql — shared include (used by 03 and 04), needs include_game_validity.sql.
-- The legacy match series to import and their mittag status. A match is skipped when it
-- has no games, contains an invalid game, or its target is outside mittag's allowed
-- 100..10000 in steps of 50 (ADR 0008). Status mapping: completed with winning_team ->
-- WON (side = team - 1); completed without one -> DRAW on a computed tie at/above the
-- target, else ABANDONED; active -> ABANDONED. Totals come from the legacy total_score,
-- which 04 separately proves equal to the recomputed scores.
CREATE TEMP TABLE match_totals AS
SELECT g.match_id,
       sum(g.total_1) AS t1,
       sum(g.total_2) AS t2
FROM games_valid g
WHERE g.match_id IS NOT NULL
  AND g.invalid_reason IS NULL
GROUP BY g.match_id;

CREATE TEMP TABLE matches_import AS
SELECT m.id,
       m.created_at,
       m.target_points,
       m.status,
       m.winning_team,
       CASE
           WHEN (SELECT count(*) FROM games_valid g WHERE g.match_id = m.id) = 0
               THEN 'no games'
           WHEN (SELECT count(*) FROM games_valid g WHERE g.match_id = m.id AND g.invalid_reason IS NOT NULL) > 0
               THEN 'contains an invalid game'
           WHEN m.target_points < 100 OR m.target_points > 10000 OR m.target_points % 50 <> 0
               THEN 'target ' || m.target_points || ' outside 100..10000 in steps of 50'
           ELSE NULL
       END AS skip_reason
FROM legacy.match_series m;

CREATE TEMP TABLE matches_final AS
SELECT m.id,
       m.created_at,
       m.target_points,
       CASE
           WHEN m.status = 'completed' AND m.winning_team IS NOT NULL THEN 'WON'
           WHEN m.status = 'completed' AND m.winning_team IS NULL
                AND t.t1 = t.t2 AND t.t1 >= m.target_points THEN 'DRAW'
           ELSE 'ABANDONED'
       END AS new_status,
       CASE WHEN m.status = 'completed' AND m.winning_team IS NOT NULL
            THEN m.winning_team - 1 END AS winning_side
FROM matches_import m
LEFT JOIN match_totals t ON t.match_id = m.id
WHERE m.skip_reason IS NULL;

-- The games of imported matches, numbered by timestamp within their match.
CREATE TEMP TABLE match_game_numbers AS
SELECT g.id AS game_id,
       g.match_id,
       row_number() OVER (PARTITION BY g.match_id ORDER BY g.timestamp, g.id) AS game_number
FROM games_valid g
WHERE g.match_id IS NOT NULL
  AND g.invalid_reason IS NULL
  AND g.match_id IN (SELECT id FROM matches_final);

-- The match Play's seats (ADR 0005): seats 0-3 are the first game's line-up; players who
-- only appear in later games follow from seat 4, by first appearance.
CREATE TEMP TABLE match_play_seats AS
WITH mg AS (SELECT game_id, match_id, game_number FROM match_game_numbers),
first_game AS (SELECT match_id, game_id FROM mg WHERE game_number = 1),
parts AS (
    SELECT DISTINCT ON (p.player_id, mg.match_id) p.player_id, mg.match_id, mg.game_number, p.position
    FROM game_parts p
    JOIN mg ON mg.game_id = p.game_id
    ORDER BY p.player_id, mg.match_id, mg.game_number, p.position
),
subs AS (
    SELECT pa.match_id, pa.player_id, pa.game_number, pa.position
    FROM parts pa
    LEFT JOIN first_game fg ON fg.match_id = pa.match_id
    WHERE fg.match_id IS NULL
),
subs_seated AS (
    SELECT match_id, player_id,
           4 + row_number() OVER (PARTITION BY match_id ORDER BY game_number, position) - 1 AS seat
    FROM subs
)
SELECT fg.match_id AS play_id, fp.player_id, fp.seat
FROM first_game fg
JOIN game_parts fp ON fp.game_id = fg.game_id
UNION ALL
SELECT match_id, player_id, seat FROM subs_seated;
