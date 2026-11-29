package mittag.core.domain

/** A Player's place in one Circle, which makes them pickable there (glossary: Circle Membership). */
data class CircleMembership(
    val circleId: CircleId,
    val playerId: PlayerId,
)
