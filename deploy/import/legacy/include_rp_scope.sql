-- include_rp_scope.sql — shared include (used by 02 and 04), needs round_card_map.sql.
-- The legacy Rebel Princess games to import (those with at least one round
-- participant), their play seats (distinct players by first appearance, insertion
-- order) and their rounds with the card mapping. Excluded rounds (team-mode or unknown
-- modifier) are kept in rp_rounds_all for the report; rp_rounds_import renumbers the
-- remaining ones 1..n per play.
CREATE TEMP TABLE rp_games_import AS
SELECT g.id, g.timestamp
FROM legacy.rp_games g
WHERE EXISTS (
    SELECT 1
    FROM legacy.rp_rounds r
    JOIN legacy.rp_round_participants rrp ON rrp.round_id = r.id
    WHERE r.game_id = g.id
);

CREATE TEMP TABLE rp_seats AS
SELECT r.game_id,
       rrp.player_id,
       row_number() OVER (PARTITION BY r.game_id ORDER BY min(rrp.id)) - 1 AS seat
FROM legacy.rp_round_participants rrp
JOIN legacy.rp_rounds r ON r.id = rrp.round_id
WHERE r.game_id IN (SELECT id FROM rp_games_import)
GROUP BY r.game_id, rrp.player_id;

CREATE TEMP TABLE rp_rounds_all AS
SELECT r.id,
       r.game_id,
       coalesce(lower(trim(r.round_modifier)), '-') AS modifier,
       m.card,
       coalesce(m.excluded, true) AS excluded,
       CASE WHEN m.modifier IS NULL
            THEN 'unknown modifier ''' || coalesce(r.round_modifier, '<null>') || ''''
            ELSE m.reason END AS reason,
       (SELECT min(rrp.id) FROM legacy.rp_round_participants rrp WHERE rrp.round_id = r.id) AS first_participant_id
FROM legacy.rp_rounds r
LEFT JOIN round_card_map m ON m.modifier = coalesce(lower(trim(r.round_modifier)), '-')
WHERE r.game_id IN (SELECT id FROM rp_games_import);

CREATE TEMP TABLE rp_rounds_import AS
SELECT id,
       game_id,
       card,
       row_number() OVER (PARTITION BY game_id ORDER BY first_participant_id NULLS LAST, id) AS round_number
FROM rp_rounds_all
WHERE NOT excluded;
