-- include_game_validity.sql — shared include (used by 03 and 04): the legacy Tichu games
-- with their seats, base scores and a validity verdict. A game is valid when it satisfies
-- what tichu-core enforces on read (base scores sum to 100, or both 0 on a double win;
-- positions 1..4 unique, or the double-win team holding exactly 1 and 2; bombs 0..3;
-- exactly 4 participants in two teams; one call at most). Invalid games are excluded
-- from the import and reported, so the app never reads a game tichu-core would reject.
CREATE TEMP TABLE game_parts AS
SELECT gp.game_id,
       gp.player_id,
       row_number() OVER (PARTITION BY gp.game_id ORDER BY gp.team, gp.position, gp.id) - 1 AS seat,
       gp.team,
       gp.position,
       CASE
           WHEN gp.grand_tichu_call AND gp.tichu_call THEN NULL -- invalid: both call flags set
           WHEN gp.grand_tichu_call THEN 'GRAND'
           WHEN gp.tichu_call       THEN 'SMALL'
           ELSE 'NONE'
       END AS call,
       coalesce(gp.bomb_count, 0) AS bombs
FROM legacy.game_participants gp;

CREATE TEMP TABLE game_scores_t AS
SELECT game_id,
       max(score)       FILTER (WHERE team = 1) AS base_0,
       max(score)       FILTER (WHERE team = 2) AS base_1,
       bool_or(double_win) FILTER (WHERE team = 1) AS dw_1,
       bool_or(double_win) FILTER (WHERE team = 2) AS dw_2,
       sum(total_score) FILTER (WHERE team = 1) AS total_1,
       sum(total_score) FILTER (WHERE team = 2) AS total_2
FROM legacy.game_scores
GROUP BY game_id;

CREATE TEMP TABLE games_valid AS
SELECT g.id,
       g.timestamp,
       coalesce(g.beschiss, false) AS beschiss,
       g.match_id,
       s.base_0,
       s.base_1,
       coalesce(s.dw_1, false) AS dw_1,
       coalesce(s.dw_2, false) AS dw_2,
       s.total_1,
       s.total_2,
       -- The team holding both positions 1 and 2, if any: the double win the positions imply.
       (SELECT p.team FROM game_parts p
        WHERE p.game_id = g.id AND p.position IN (1, 2)
        GROUP BY p.team HAVING count(*) = 2 LIMIT 1) AS pos_dw_team,
       CASE
           WHEN (SELECT count(*) FROM game_parts p WHERE p.game_id = g.id) <> 4
               THEN 'participant count is not 4'
           WHEN (SELECT count(DISTINCT p.team) FROM game_parts p WHERE p.game_id = g.id) <> 2
               OR (SELECT count(*) FROM game_parts p WHERE p.game_id = g.id AND p.team NOT IN (1, 2)) > 0
               THEN 'teams are not two teams of 1 and 2'
           WHEN (SELECT count(*) FROM legacy.game_scores gs WHERE gs.game_id = g.id) <> 2
               THEN 'score row count is not 2'
           WHEN (SELECT count(*) FROM game_parts p WHERE p.game_id = g.id AND p.call IS NULL) > 0
               THEN 'tichu_call and grand_tichu_call are both set'
           WHEN (SELECT count(*) FROM game_parts p WHERE p.game_id = g.id AND (p.bombs < 0 OR p.bombs > 3)) > 0
               THEN 'bomb count outside 0..3'
           WHEN (SELECT count(*) FROM game_parts p WHERE p.game_id = g.id AND p.position IS NULL) > 0
               THEN 'missing position'
           WHEN (SELECT count(*) FROM game_parts p WHERE p.game_id = g.id AND p.position NOT IN (1, 2, 3, 4)) > 0
               THEN 'position outside 1..4'
           WHEN coalesce(s.dw_1, false) AND coalesce(s.dw_2, false)
               THEN 'both teams flagged double win'
           WHEN (SELECT p.team FROM game_parts p
                 WHERE p.game_id = g.id AND p.position IN (1, 2)
                 GROUP BY p.team HAVING count(*) = 2 LIMIT 1) IS NOT NULL
               AND NOT ((SELECT p.team FROM game_parts p
                          WHERE p.game_id = g.id AND p.position IN (1, 2)
                          GROUP BY p.team HAVING count(*) = 2 LIMIT 1) = 1 AND coalesce(s.dw_1, false)
                         OR (SELECT p.team FROM game_parts p
                             WHERE p.game_id = g.id AND p.position IN (1, 2)
                             GROUP BY p.team HAVING count(*) = 2 LIMIT 1) = 2 AND coalesce(s.dw_2, false))
               THEN 'positions imply a double win but the double_win flag is not set for that team'
           WHEN (SELECT p.team FROM game_parts p
                 WHERE p.game_id = g.id AND p.position IN (1, 2)
                 GROUP BY p.team HAVING count(*) = 2 LIMIT 1) IS NULL
               AND (coalesce(s.dw_1, false) OR coalesce(s.dw_2, false))
               THEN 'double_win flag set but no team holds positions 1 and 2'
           WHEN coalesce(s.dw_1, false) OR coalesce(s.dw_2, false) THEN
               CASE
                   WHEN coalesce(s.base_0, 0) <> 0 OR coalesce(s.base_1, 0) <> 0
                       THEN 'double win with non-zero base scores'
                   ELSE NULL
               END
           ELSE
               CASE
                   WHEN (SELECT count(DISTINCT p.position) FROM game_parts p WHERE p.game_id = g.id) <> 4
                       THEN 'positions are not unique 1..4'
                   WHEN coalesce(s.base_0, 0) + coalesce(s.base_1, 0) <> 100
                       THEN 'base scores do not sum to 100'
                   ELSE NULL
               END
       END AS invalid_reason
FROM legacy.games g
LEFT JOIN game_scores_t s ON s.game_id = g.id;
