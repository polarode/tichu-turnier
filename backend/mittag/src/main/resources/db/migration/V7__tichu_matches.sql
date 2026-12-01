-- A Play stays in progress while it gains Games (ADR 0005): last_activity_at is bumped when it gains content, and
-- finished_at is set when its Game Type ends it (cleared on a reopen). Existing Plays are Standalone Games, which
-- are finished when recorded, so both start at started_at. Lists read by circle_id and last_activity_at.
ALTER TABLE plays ADD COLUMN last_activity_at TIMESTAMPTZ NULL;
ALTER TABLE plays ADD COLUMN finished_at TIMESTAMPTZ NULL;
UPDATE plays SET last_activity_at = started_at, finished_at = started_at;
ALTER TABLE plays ALTER COLUMN last_activity_at SET NOT NULL;

DROP INDEX plays_circle_id_started_at_idx;
CREATE INDEX plays_circle_id_last_activity_at_idx ON plays (circle_id, last_activity_at);

-- The Games and their seats are rebuilt rather than altered: the Game gets its own id and number, and the seat moves
-- from the Play's participant to the Game, naming its Player or Guest directly. The old rows are staged first, so the
-- new tables take their own constraint names.
CREATE TABLE tichu_games_v6 AS
SELECT g.play_id, g.base_score_0, g.base_score_1, g.beschiss, p.started_at AS recorded_at
FROM tichu_games g
JOIN plays p ON p.id = g.play_id;

CREATE TABLE tichu_game_seats_v6 AS
SELECT s.play_id, s.seat, s.position, s.call, s.bombs, p.player_id, p.guest_name
FROM tichu_game_seats s
JOIN play_participants p ON p.play_id = s.play_id AND p.seat = s.seat;

DROP TABLE tichu_game_seats;
DROP TABLE tichu_games;

-- The Tichu Game of a Play (game type TICHU). Its id is its own; a Standalone Game is numbered 1 and its id is the
-- Play's id, so existing Games keep their identity. The time it was recorded, which gives each Game of a Match its own
-- time; a migrated Game takes its Play's started_at. The two base scores, which tichu-core turns into the scores,
-- and whether the Game was a Beschiss. Scores are not stored; they are derived from these facts.
CREATE TABLE tichu_games (
    id           TEXT PRIMARY KEY,
    play_id      TEXT NOT NULL REFERENCES plays (id) ON DELETE CASCADE,
    game_number  INTEGER NOT NULL CHECK (game_number >= 1),
    recorded_at  TIMESTAMPTZ NOT NULL,
    base_score_0 INTEGER NOT NULL,
    base_score_1 INTEGER NOT NULL,
    beschiss     BOOLEAN NOT NULL,
    UNIQUE (play_id, game_number)
);

-- The facts of each seat of a Tichu Game. Seats 0 and 1 are the first team, 2 and 3 the second. The seat names its
-- Player or its Guest directly, exactly one of them; a Guest name is per Play. A Player is kept by reference with
-- ON DELETE RESTRICT: a recorded Game is history, so deleting a Player who has taken part in one is refused. Position
-- is 1 to 4, NULL when the player never finished (a double win); no two seats of one Game share a position.
CREATE TABLE tichu_game_seats (
    game_id     TEXT NOT NULL REFERENCES tichu_games (id) ON DELETE CASCADE,
    seat        INTEGER NOT NULL CHECK (seat BETWEEN 0 AND 3),
    player_id   TEXT NULL REFERENCES players (id) ON DELETE RESTRICT,
    guest_name  VARCHAR(40) NULL,
    position    INTEGER NULL CHECK (position BETWEEN 1 AND 4),
    call        TEXT NOT NULL CHECK (call IN ('NONE', 'SMALL', 'GRAND')),
    bombs       INTEGER NOT NULL CHECK (bombs BETWEEN 0 AND 3),
    PRIMARY KEY (game_id, seat),
    CHECK ((player_id IS NULL) <> (guest_name IS NULL)),
    UNIQUE (game_id, position)
);

-- Deleting a Player checks the seats that point at it; the primary key covers lookups by game_id.
CREATE INDEX tichu_game_seats_player_id_idx ON tichu_game_seats (player_id);

INSERT INTO tichu_games (id, play_id, game_number, recorded_at, base_score_0, base_score_1, beschiss)
SELECT play_id, play_id, 1, recorded_at, base_score_0, base_score_1, beschiss FROM tichu_games_v6;

INSERT INTO tichu_game_seats (game_id, seat, player_id, guest_name, position, call, bombs)
SELECT play_id, seat, player_id, guest_name, position, call, bombs FROM tichu_game_seats_v6;

DROP TABLE tichu_game_seats_v6;
DROP TABLE tichu_games_v6;

-- A Tichu Match (ADR 0005): one Play that gains Games until a Side reaches the Target. Target is 100 to 10000 in
-- steps of 50. The status is RUNNING until it ends WON (with the winning Side, 0 or 1), DRAW or ABANDONED. A Standalone
-- Game has no row here.
CREATE TABLE tichu_matches (
    play_id      TEXT PRIMARY KEY REFERENCES plays (id) ON DELETE CASCADE,
    target       INTEGER NOT NULL CHECK (target BETWEEN 100 AND 10000 AND target % 50 = 0),
    status       TEXT NOT NULL CHECK (status IN ('RUNNING', 'WON', 'DRAW', 'ABANDONED')),
    winning_side INTEGER NULL CHECK (winning_side IN (0, 1)),
    CHECK ((status = 'WON') = (winning_side IS NOT NULL))
);
