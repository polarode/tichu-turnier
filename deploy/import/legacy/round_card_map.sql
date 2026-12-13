-- round_card_map.sql — shared include (ADR 0006, ADR 0007, ADR 0008): maps the old
-- score-tracker's round-modifier letters (2nd edition + expansion, as the old app's
-- picker listed them) onto mittag's RoundCard name keys. "-" ("ohne") and "a" both mean
-- no special rule, which is ONCE_UPON_A_TIME. Team-mode cards (en..es) are not in
-- mittag's catalogue and are marked excluded; unknown modifiers are excluded by the
-- LEFT JOIN in the including script.
CREATE TEMP TABLE round_card_map AS
SELECT * FROM (VALUES
    ('-',  'ONCE_UPON_A_TIME',              false, ''),
    ('a',  'ONCE_UPON_A_TIME',              false, ''),
    ('b',  'INVITATION',                    false, ''),
    ('c',  'MASQUERADE_BALL',               false, ''),
    ('d',  'ROYAL_DECREE',                  false, ''),
    ('e',  'MUSICAL_CHAIRS',                false, ''),
    ('f',  'PETS_REVENGE',                  false, ''),
    ('g',  'LATE_TO_THE_BALL',              false, ''),
    ('h',  'POISONED_APPLE',                false, ''),
    ('i',  'CRYSTAL_CLEAR',                 false, ''),
    ('j',  'UPSIDE_DOWN',                   false, ''),
    ('k',  'DANCING_QUEENS',                false, ''),
    ('l',  'THE_PRINCE_ALWAYS_RINGS_TWICE', false, ''),
    ('m',  'WEDDING_GIFT',                  false, ''),
    ('n',  'AFTER_PARTY',                   false, ''),
    ('o',  'BATHROOM_BREAK',                false, ''),
    ('p',  'SINGLE_FAIRY',                  false, ''),
    ('q',  'BLIND_MANS_BLUFF',              false, ''),
    ('r',  'MIDNIGHT_MAKEOVER',             false, ''),
    ('s',  'PASS_THE_BOUQUET',              false, ''),
    ('t',  'HAGGLE_WITH_THE_HAG',           false, ''),
    ('u',  'ODDS_AND_EVENS',                false, ''),
    ('eg', 'THE_SAME_OLD_STORY',            false, ''),
    ('eh', 'BEQUEATHED',                    false, ''),
    ('ei', 'SURPRISE_WEDDING',              false, ''),
    ('ej', 'ITS_2_DRAFTY_IN_HERE',          false, ''),
    ('ek', 'POISONED_GIFT',                 false, ''),
    ('el', 'SECRET_BID',                    false, ''),
    ('em', 'SUM_ENCHANTED_EVENING',         false, ''),
    ('en', NULL, true, 'team-mode card, not in mittag''s catalogue'),
    ('eo', NULL, true, 'team-mode card, not in mittag''s catalogue'),
    ('ep', NULL, true, 'team-mode card, not in mittag''s catalogue'),
    ('eq', NULL, true, 'team-mode card, not in mittag''s catalogue'),
    ('er', NULL, true, 'team-mode card, not in mittag''s catalogue'),
    ('es', NULL, true, 'team-mode card, not in mittag''s catalogue')
) AS v(modifier, card, excluded, reason);
