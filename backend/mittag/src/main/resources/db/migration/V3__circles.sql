-- Circles and their Circle Admins (core, unprefixed). A Circle's slug is unique and fixed after
-- creation; the Shared Login password is held only as a bcrypt hash.
CREATE TABLE circles (
    id                         TEXT PRIMARY KEY,
    slug                       TEXT NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9-]{3,40}$'),
    name                       TEXT NOT NULL,
    shared_login_password_hash TEXT NOT NULL,
    created_at                 TIMESTAMPTZ NOT NULL
);

-- One row per Account that manages a Circle. Deleting either side removes the row.
CREATE TABLE circle_admins (
    circle_id  TEXT NOT NULL REFERENCES circles (id) ON DELETE CASCADE,
    account_id TEXT NOT NULL REFERENCES accounts (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (circle_id, account_id)
);
