package mittag.rebelprincess.domain

import mittag.core.domain.PlayParticipant

/**
 * One deal of Rebel Princess under one Round Card, with each seated player's Proposals (glossary:
 * Round). A participant is identified by its Play-level [PlayParticipant]: a person keeps one Play
 * seat across Rounds even when the Round's line-up changes, because the seat is part of equality.
 */
data class Round(val card: RoundCard, val proposals: Map<PlayParticipant, Int>)
