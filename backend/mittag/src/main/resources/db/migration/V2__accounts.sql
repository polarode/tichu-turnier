-- Owner accounts and their login sessions. An account comes from configuration (the Owner
-- bootstrap), never from a request; role holds only OWNER for now.
CREATE TABLE accounts (
    id            TEXT PRIMARY KEY,
    email         TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    role          TEXT NOT NULL CHECK (role IN ('OWNER')),
    created_at    TIMESTAMPTZ NOT NULL
);

-- Only the SHA-256 digest of the session token is stored. renewed_at is the moment the expiry
-- was last set: the login, then each sliding renewal.
CREATE TABLE account_sessions (
    token_hash  TEXT PRIMARY KEY,
    account_id  TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
    expires_at  TIMESTAMPTZ NOT NULL,
    renewed_at  TIMESTAMPTZ NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL
);

-- The expired-session sweep deletes by expires_at; without this index it scans the table.
CREATE INDEX account_sessions_expires_at_idx ON account_sessions (expires_at);
