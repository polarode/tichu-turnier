package mittag.core.infra.rest

import mittag.core.domain.Player

/**
 * Wire DTOs for the Player endpoints. The name is checked by the use case, so the body declares it nullable and
 * a missing one is answered as a field error, not as an unreadable body.
 */
data class AddPlayerBody(
    val name: String? = null,
)

/** A Player as the Circle lists and adds it. */
data class PlayerDto(
    val id: String,
    val name: String,
)

/** The Players of one Circle, sorted by name. */
data class PlayersDto(
    val players: List<PlayerDto>,
)

internal fun Player.toDto() = PlayerDto(id = id.value, name = name)
