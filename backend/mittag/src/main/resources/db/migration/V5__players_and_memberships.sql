-- Players and their Circle Memberships (core, unprefixed). A Player's name is unique across all Circles, ignoring
-- case and spacing: name_key is the normalized name lower-cased, computed by the domain, so the UNIQUE constraint
-- enforces it. Deleting a Circle or a Player removes the memberships that point at it.
CREATE TABLE players (
    id          TEXT PRIMARY KEY,
    name        TEXT NOT NULL,
    name_key    TEXT NOT NULL CONSTRAINT players_name_key_key UNIQUE,
    created_at  TIMESTAMPTZ NOT NULL
);

-- A Player's place in one Circle. The pair is the key; a Player may sit in several Circles.
CREATE TABLE circle_memberships (
    circle_id  TEXT NOT NULL REFERENCES circles (id) ON DELETE CASCADE,
    player_id  TEXT NOT NULL REFERENCES players (id) ON DELETE CASCADE,
    PRIMARY KEY (circle_id, player_id)
);

-- Deleting a Player finds its memberships by player_id; the primary key covers lookups by circle_id.
CREATE INDEX circle_memberships_player_id_idx ON circle_memberships (player_id);
