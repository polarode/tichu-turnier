-- include_legacy_players_keyed.sql — shared include: legacy players with the name_key
-- mittag computes them with (normalizePlayerName + lowercase: collapse every run of
-- whitespace into one space, trim, lowercase). Used for matching against the existing
-- players' stored name_key.
CREATE TEMP TABLE legacy_players_keyed AS
SELECT l.id,
       l.name,
       l.created_at,
       lower(trim(regexp_replace(l.name, '\s+', ' ', 'g'))) AS name_key
FROM legacy.players l;
