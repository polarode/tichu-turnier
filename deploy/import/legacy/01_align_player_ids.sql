-- 01_align_player_ids.sql — align mittag's Player ids with the old score-tracker's
-- uuids (ADR 0008). One transaction: any failed precheck aborts with nothing written.
--
-- Run from this directory with:
--   psql -v ON_ERROR_STOP=1 -v circle_slug=<slug> -f 01_align_player_ids.sql
-- after 00_load_legacy_schema.sh. The target must be fresh: if any player already
-- carries a legacy id, the precheck aborts (reset from the prod dump instead of
-- re-running on top of an import).
BEGIN;

\i include_params.sql
\i include_legacy_guests.sql
\i include_legacy_players_keyed.sql
\i include_player_aliases.sql

-- Each existing player's key to match against legacy name_keys: its own name_key, or
-- the alias target when the player was renamed (see include_player_aliases.sql).
CREATE TEMP TABLE key_map AS
SELECT p.id AS player_id,
       coalesce(a.legacy_name_key, p.name_key) AS match_key
FROM players p
LEFT JOIN player_name_alias a ON a.new_name_key = p.name_key;

-- Precheck 0: every alias resolves to exactly one existing player and one legacy player.
DO $$
DECLARE bad int;
BEGIN
    SELECT count(*) INTO bad
    FROM player_name_alias a
    WHERE (SELECT count(*) FROM players p WHERE p.name_key = a.new_name_key) <> 1
       OR (SELECT count(*) FROM legacy_players_keyed l WHERE l.name_key = a.legacy_name_key) <> 1;
    IF bad > 0 THEN
        RAISE EXCEPTION '% player_name_alias rows do not resolve to exactly one player on each side', bad;
    END IF;
END $$;

-- Precheck 1: the target circle exists exactly once.
DO $$
DECLARE n int;
BEGIN
    SELECT count(*) INTO n FROM circles WHERE slug = (SELECT circle_slug FROM import_params);
    IF n <> 1 THEN
        RAISE EXCEPTION 'circle slug % matches % circles rows, expected exactly 1',
            (SELECT circle_slug FROM import_params), n;
    END IF;
END $$;

-- Precheck 2: fresh target — no player yet carries a legacy id.
DO $$
DECLARE n int;
BEGIN
    SELECT count(*) INTO n FROM players p JOIN legacy.players l ON l.id::text = p.id;
    IF n > 0 THEN
        RAISE EXCEPTION '% players already carry a legacy id — target is not fresh; reset from the prod dump before re-running', n;
    END IF;
END $$;

-- Precheck 3: every player seated in a play of the target circle matches exactly one
-- non-guest legacy player by name_key (or alias).
DO $$
DECLARE bad int;
BEGIN
    SELECT count(*) INTO bad FROM (
        SELECT km.player_id
        FROM key_map km
        JOIN play_participants pp ON pp.player_id = km.player_id
        JOIN plays pl ON pl.id = pp.play_id
        JOIN circles c ON c.id = pl.circle_id
        WHERE c.slug = (SELECT circle_slug FROM import_params)
        GROUP BY km.player_id, km.match_key
        HAVING (SELECT count(*) FROM legacy_players_keyed l
                WHERE l.id NOT IN (SELECT id FROM legacy_guests)
                  AND l.name_key = km.match_key) <> 1
    ) t;
    IF bad > 0 THEN
        RAISE EXCEPTION '% players of the target circle''s plays match no or several legacy players by name_key (add a row to include_player_aliases.sql for renames)', bad;
    END IF;
END $$;

-- Precheck 4: legacy non-guest name_keys are unique (otherwise they could not all be
-- inserted under the UNIQUE constraint).
DO $$
DECLARE bad int;
BEGIN
    SELECT count(*) INTO bad FROM (
        SELECT l.name_key
        FROM legacy_players_keyed l
        WHERE l.id NOT IN (SELECT id FROM legacy_guests)
        GROUP BY l.name_key
        HAVING count(*) > 1
    ) t;
    IF bad > 0 THEN
        RAISE EXCEPTION '% legacy name_keys are shared by several non-guest legacy players', bad;
    END IF;
END $$;

-- The id map: existing player -> legacy uuid. Built before precheck 5 so that precheck 5
-- can tell "collision with a player being rewritten" (fine) from "collision with one that
-- is not" (would violate UNIQUE on insert).
CREATE TEMP TABLE player_id_map AS
SELECT km.player_id AS new_id, l.id::text AS legacy_id
FROM key_map km
JOIN legacy_players_keyed l ON l.name_key = km.match_key
WHERE l.id NOT IN (SELECT id FROM legacy_guests);

-- Precheck 5: no legacy non-guest player that stays unmatched collides (on raw name_key)
-- with an existing player — it would violate UNIQUE(name_key) when inserted.
DO $$
DECLARE bad int;
BEGIN
    SELECT count(*) INTO bad
    FROM legacy_players_keyed l
    WHERE l.id NOT IN (SELECT id FROM legacy_guests)
      AND l.id::text NOT IN (SELECT legacy_id FROM player_id_map)
      AND EXISTS (SELECT 1 FROM players p WHERE p.name_key = l.name_key);
    IF bad > 0 THEN
        RAISE EXCEPTION '% unmatched legacy name_keys collide with existing players — resolve manually first', bad;
    END IF;
END $$;

-- Precheck 6: no existing player matches a legacy guest by name_key (a guest must never
-- be rewritten into a Player).
DO $$
DECLARE bad int;
BEGIN
    SELECT count(*) INTO bad
    FROM players p
    JOIN legacy_guests g ON lower(trim(regexp_replace(g.name, '\s+', ' ', 'g'))) = p.name_key;
    IF bad > 0 THEN
        RAISE EXCEPTION '% existing players are named like a legacy guest (Gast N) — resolve manually first', bad;
    END IF;
END $$;

-- Precheck 7: the three FKs referencing players(id) exist under their expected names
-- (schema-drift guard before dropping them).
DO $$
DECLARE n int;
BEGIN
    SELECT count(*) INTO n
    FROM pg_constraint
    WHERE conname IN ('circle_memberships_player_id_fkey',
                      'play_participants_player_id_fkey',
                      'tichu_game_seats_player_id_fkey')
      AND confrelid = 'players'::regclass
      AND contype = 'f';
    IF n <> 3 THEN
        RAISE EXCEPTION 'expected the 3 player FKs, found % — the schema changed, adjust this script', n;
    END IF;
END $$;

-- Precheck 8: the map is one-to-one (each legacy id claimed by at most one player).
DO $$
DECLARE n int;
BEGIN
    SELECT count(*) INTO n FROM (SELECT legacy_id FROM player_id_map GROUP BY legacy_id HAVING count(*) > 1) t;
    IF n > 0 THEN
        RAISE EXCEPTION '% legacy players are claimed by several existing players', n;
    END IF;
END $$;

-- Rewrite: drop the three FKs (they have no ON UPDATE CASCADE), move all references to
-- the legacy ids, then re-add the FKs — re-adding validates them.
ALTER TABLE circle_memberships DROP CONSTRAINT circle_memberships_player_id_fkey;
ALTER TABLE play_participants   DROP CONSTRAINT play_participants_player_id_fkey;
ALTER TABLE tichu_game_seats     DROP CONSTRAINT tichu_game_seats_player_id_fkey;

UPDATE circle_memberships cm SET player_id = m.legacy_id FROM player_id_map m WHERE cm.player_id = m.new_id;
UPDATE play_participants  pp SET player_id = m.legacy_id FROM player_id_map m WHERE pp.player_id = m.new_id;
UPDATE tichu_game_seats    s  SET player_id = m.legacy_id FROM player_id_map m WHERE s.player_id  = m.new_id;
UPDATE players             p  SET id = m.legacy_id FROM player_id_map m WHERE p.id = m.new_id;

ALTER TABLE circle_memberships ADD CONSTRAINT circle_memberships_player_id_fkey FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE CASCADE;
ALTER TABLE play_participants   ADD CONSTRAINT play_participants_player_id_fkey   FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE RESTRICT;
ALTER TABLE tichu_game_seats     ADD CONSTRAINT tichu_game_seats_player_id_fkey     FOREIGN KEY (player_id) REFERENCES players (id) ON DELETE RESTRICT;

-- Insert the legacy players that do not exist yet, with their old uuid, normalized name
-- and created_at.
INSERT INTO players (id, name, name_key, created_at)
SELECT l.id::text, trim(regexp_replace(l.name, '\s+', ' ', 'g')), l.name_key, l.created_at
FROM legacy_players_keyed l
WHERE l.id NOT IN (SELECT id FROM legacy_guests)
  AND l.id::text NOT IN (SELECT id FROM players)
ON CONFLICT (id) DO NOTHING;

-- Every legacy non-guest player joins the target circle.
INSERT INTO circle_memberships (circle_id, player_id)
SELECT c.id, l.id::text
FROM circles c
JOIN legacy_players_keyed l ON l.id NOT IN (SELECT id FROM legacy_guests)
JOIN players p ON p.id = l.id::text
WHERE c.slug = (SELECT circle_slug FROM import_params)
ON CONFLICT DO NOTHING;

-- Report.
SELECT (SELECT count(*) FROM player_id_map) AS ids_rewritten,
       (SELECT count(*) FROM players p JOIN legacy_players_keyed l ON l.id::text = p.id
         WHERE l.id NOT IN (SELECT id FROM legacy_guests)) AS legacy_players_present,
       (SELECT count(*) FROM circle_memberships cm JOIN circles c ON c.id = cm.circle_id
         WHERE c.slug = (SELECT circle_slug FROM import_params)) AS members_of_target_circle;

SELECT id, name FROM legacy_guests ORDER BY name;

COMMIT;
