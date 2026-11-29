package mittag.core.domain

/** Outbound port: persistence for [Player]. Implemented in `infra/persistence`. */
interface PlayerRepository {

    fun save(player: Player): Player

    /** True when a Player with this name key exists in any Circle; the key comes from [playerNameKey]. */
    fun existsByNameKey(nameKey: String): Boolean

    /** The Players with a Circle Membership in [circleId], in no particular order; the use case sorts. */
    fun findByCircle(circleId: CircleId): List<Player>
}
