-- Plays (core, unprefixed, ADR 0003): the index row every recorded game of any Game Type gets. A Play belongs to
-- one Circle and starts at its server time; the Game Type says what its own record means (TICHU, ...).
CREATE TABLE plays (
    id          TEXT PRIMARY KEY,
    circle_id   TEXT NOT NULL REFERENCES circles (id) ON DELETE CASCADE,
    game_type   TEXT NOT NULL,
    started_at  TIMESTAMPTZ NOT NULL
);

-- Lists of a Circle's Plays in time order, read by circle_id and started_at.
CREATE INDEX plays_circle_id_started_at_idx ON plays (circle_id, started_at);

-- Who sat in each seat of a Play: exactly one Player or one Guest. Seat numbers start at 0.
-- A Player is kept by reference with ON DELETE RESTRICT: a recorded Play is history, so deleting a Player who
-- has taken part in one is refused, rather than erasing the Play's line-up. The Guest name is per Play only.
CREATE TABLE play_participants (
    play_id     TEXT NOT NULL REFERENCES plays (id) ON DELETE CASCADE,
    seat        INTEGER NOT NULL CHECK (seat >= 0),
    player_id   TEXT NULL REFERENCES players (id) ON DELETE RESTRICT,
    guest_name  VARCHAR(40) NULL,
    PRIMARY KEY (play_id, seat),
    CHECK ((player_id IS NULL) <> (guest_name IS NULL))
);

-- Deleting a Player checks the participants that point at it; the primary key covers lookups by play_id.
CREATE INDEX play_participants_player_id_idx ON play_participants (player_id);

-- The Tichu Game of a Play (game type TICHU): the two base scores, which tichu-core turns into the scores, and
-- whether the Game was a Beschiss. Scores are not stored; they are derived from these facts.
CREATE TABLE tichu_games (
    play_id      TEXT PRIMARY KEY REFERENCES plays (id) ON DELETE CASCADE,
    base_score_0 INTEGER NOT NULL,
    base_score_1 INTEGER NOT NULL,
    beschiss     BOOLEAN NOT NULL
);

-- The facts of each seat of a Tichu Game. Seats 0 and 1 are the first team, 2 and 3 the second. The seat points
-- at the Play's participant, so a seat exists only for a participant. Position is 1 to 4, NULL when the player
-- never finished (a double win); no two seats of one Game share a position.
CREATE TABLE tichu_game_seats (
    play_id   TEXT NOT NULL REFERENCES tichu_games (play_id) ON DELETE CASCADE,
    seat      INTEGER NOT NULL CHECK (seat BETWEEN 0 AND 3),
    position  INTEGER NULL CHECK (position BETWEEN 1 AND 4),
    call      TEXT NOT NULL CHECK (call IN ('NONE', 'SMALL', 'GRAND')),
    bombs     INTEGER NOT NULL CHECK (bombs BETWEEN 0 AND 3),
    PRIMARY KEY (play_id, seat),
    FOREIGN KEY (play_id, seat) REFERENCES play_participants (play_id, seat) ON DELETE CASCADE,
    UNIQUE (play_id, position)
);
