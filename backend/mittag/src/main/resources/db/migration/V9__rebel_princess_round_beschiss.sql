-- Whether a Round was flagged Beschiss: the loose, playful accusation at the table, carrying no scoring consequence (see the
-- glossary). Rounds recorded before the flag existed are not flagged, so the default covers them.
ALTER TABLE rebel_princess_rounds ADD COLUMN beschiss BOOLEAN NOT NULL DEFAULT FALSE;
