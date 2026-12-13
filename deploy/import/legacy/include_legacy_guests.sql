-- include_legacy_guests.sql — shared include: the old app's dedicated placeholder
-- players ("Gast 1", "Gast 2", ...). Per ADR 0008 they never become mittag Players;
-- the seats they held become Guests under that exact name.
CREATE TEMP TABLE legacy_guests AS
SELECT id, name FROM legacy.players WHERE name ~ '^Gast [0-9]+$';
