-- Shared Login sessions of a Circle (mittag ADR 0004). Each one travels in its own cookie that is
-- sent only to that Circle's API. Only the SHA-256 digest of the token is stored; renewed_at is the
-- moment the expiry was last set: the login, then each sliding renewal.
CREATE TABLE circle_sessions (
    token_hash  TEXT PRIMARY KEY,
    circle_id   TEXT NOT NULL REFERENCES circles (id) ON DELETE CASCADE,
    expires_at  TIMESTAMPTZ NOT NULL,
    renewed_at  TIMESTAMPTZ NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL
);

-- The expired-session sweep deletes by expires_at; without this index it scans the table.
CREATE INDEX circle_sessions_expires_at_idx ON circle_sessions (expires_at);
-- Revoking a Circle's sessions (for example on a password rotation) looks them up by circle_id.
CREATE INDEX circle_sessions_circle_id_idx ON circle_sessions (circle_id);
