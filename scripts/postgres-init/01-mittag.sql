-- Runs once, on a fresh pgdata volume, via the postgres image's docker-entrypoint-initdb.d.
-- Provisions the local role and database for backend/mittag (defaults in its application.yml).
CREATE ROLE mittag LOGIN PASSWORD 'mittag';
CREATE DATABASE mittag OWNER mittag;
