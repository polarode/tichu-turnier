package mittag.tichu.domain

/** Outbound port: persistence for [TichuGame]. Implemented in `infra/persistence`. */
interface TichuGameRepository {

    fun save(game: TichuGame): TichuGame
}
