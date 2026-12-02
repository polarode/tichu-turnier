# 0007 — Round Card rules ship one language at a time, outside the i18n catalogs

Date: 2026-12-02 · Status: accepted

## Decision

The rule printed on each Round Card is content, not screen copy. It lives in
`frontend/apps/mittag/src/features/games/rebel-princess/round-card-rule-texts.ts`, keyed by
`RoundCard` and then by language, and a language may carry all of the cards, some of them, or none.

The Round entry screen offers the picked card's rule behind an info button beside the card picker.
When the reader's language has no rule for that card, the button is not offered at all: the screen
never falls back to another language.

## Considered options

- **The de/en catalogs** (`shared/i18n/catalogs`), where every other user-facing string lives. A
  catalog parity test requires the same keys in both languages, so a half-translated card set — which
  is exactly the state we are in — would fail it. The Round entry would then have to wait for every
  translation, or break the parity rule to ship one.
- **A fallback to German with a note** where a translation is missing. The cards are printed in
  German, so this is tempting, but it puts a German paragraph on an English screen and hides which
  languages are actually finished.

## Why

The German rule texts come from the old score-tracker and now cover all 28 cards of mittag's
catalogue. The English ones are written later. Shipping the rules per language lets the feature exist
today without pretending the translations exist.

## Consequences

- `en: {}` in that module is the placeholder to fill in; filling it completes the feature for
  English. The record is keyed by `Locale`, so adding a language forces the decision.
- The texts are the printed rules, tidied: word joins broken by the old app's line wrapping are
  fixed, "Beispiel:" replaces "Beispiel.", and the paragraph breaks the printed cards carry are kept
  as a blank line, which the screen renders as separate paragraphs.
- Team-mode Round Cards (the old app's `en`–`es`) are not in mittag's catalogue and carry no text.
