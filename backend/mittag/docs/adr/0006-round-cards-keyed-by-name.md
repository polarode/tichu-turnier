# 0006 — Round Cards are stored by a stable name key, not their letter

Date: 2026-12-01 · Status: accepted

## Decision

A Rebel Princess Round stores its Round Card as a stable, edition-free key derived from
the card's name (e.g. `MASQUERADE_BALL`). The letter printed in a card's corner is not
stored; it is shown beside the card's name in the entry picker, which offers one union
catalogue of every supported card, named in de and en (amended 2026-12-07, the printed
letter being the quickest way to find the card in the box).

## Considered options

- **The printed letter**, as the old score-tracker did (`a`–`u`, `eg`–`es`). Editions
  disagree: the 2nd edition prints `c` on Masquerade Ball, the Bézier Deluxe Edition
  prints `i` on it and reuses `c` for Magic Beans. Once Deluxe is added, a letter no
  longer names one card.
- **Edition plus letter.** Unambiguous, but the same card played from two editions
  would count as two cards in statistics, and a Play would have to carry an edition.

## Why

People at the table know the cards by name, statistics should count a card once
whatever box it came from, and Rounds are stored for good, so the key must survive
editions we add later.

## Consequences

- The history import maps the old app's letters through the 2nd-edition + expansion
  letter table onto these keys. A Deluxe letter table, if ever needed, is a separate
  mapping onto the same keys. The picker's letters are the 2nd edition's, so a Deluxe
  owner reads them as a hint, not as the card's identity.
- A card's rule effect on Proposal totals hangs off its key, so a card that changes
  between editions needs its own key.
