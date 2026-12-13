-- include_player_aliases.sql — shared include (used by 01): manual name mappings for
-- players whose name in the new db differs from the legacy db (same person, different
-- spelling). new_name_key is the existing player's stored name_key, legacy_name_key the
-- legacy player's computed name_key. One row per rename, e.g. Dominik (new) = Domi
-- (legacy). Add rows here when a precheck reports a further mismatch.
CREATE TEMP TABLE player_name_alias AS
SELECT * FROM (VALUES
    ('dominik', 'domi')
) AS v(new_name_key, legacy_name_key);
