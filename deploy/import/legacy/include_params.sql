-- include_params.sql — shared include: the target circle slug as a temp table, so DO
-- blocks can read it (psql does not interpolate :vars inside dollar-quoted strings).
-- Run every phase with: psql -v circle_slug=<slug> ...
CREATE TEMP TABLE import_params AS SELECT :'circle_slug'::text AS circle_slug;
