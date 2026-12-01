-- A Rebel Princess Play (game type REBEL_PRINCESS, ADR 0003): one Play that gains Rounds until the table finishes it or
-- abandons it. Its status is RUNNING until it ends FINISHED or ABANDONED; the Play's own finished time is in plays.
CREATE TABLE rebel_princess_plays (
    play_id  TEXT PRIMARY KEY REFERENCES plays (id) ON DELETE CASCADE,
    status   TEXT NOT NULL CHECK (status IN ('RUNNING', 'FINISHED', 'ABANDONED'))
);

-- One Round of a Rebel Princess Play, played under one Round Card (stored by its name key, ADR 0006). Rounds are numbered
-- from 1 within their Play, and each number is used once.
CREATE TABLE rebel_princess_rounds (
    id            TEXT PRIMARY KEY,
    play_id       TEXT NOT NULL REFERENCES plays (id) ON DELETE CASCADE,
    round_number  INTEGER NOT NULL CHECK (round_number >= 1),
    round_card    TEXT NOT NULL,
    recorded_at   TIMESTAMPTZ NOT NULL,
    UNIQUE (play_id, round_number)
);

-- The Proposals of each seated player of a Round, by the Play's seat: a seat is one of the Play's participants, so a
-- person has one seat per Play and appears at most once in a Round. The Princess is optional and stays with the player.
CREATE TABLE rebel_princess_round_seats (
    round_id   TEXT NOT NULL REFERENCES rebel_princess_rounds (id) ON DELETE CASCADE,
    play_id    TEXT NOT NULL,
    play_seat  INTEGER NOT NULL,
    proposals  INTEGER NOT NULL,
    princess   TEXT NULL,
    PRIMARY KEY (round_id, play_seat),
    FOREIGN KEY (play_id, play_seat) REFERENCES play_participants (play_id, seat) ON DELETE CASCADE
);
