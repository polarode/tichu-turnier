package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.CircleRepository
import mittag.core.domain.GameType
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.IdGenerator
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.domain.TICHU
import mittag.tichu.domain.TichuGameRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

/**
 * The only place the Tichu use cases are turned into beans, as in core's UseCaseConfiguration. Imported by
 * main/Application.kt, next to the Tichu persistence and REST configurations.
 */
@Configuration
class TichuUseCaseConfiguration {

    /** Registers Tichu's Game Type with core, which resolves a request's `gameType` against the registered ones. */
    @Bean
    fun tichuGameType(): GameType = TICHU

    /** Contributes Tichu's details to core's recent Plays list; core collects it with the other Game Types' sources. */
    @Bean
    fun tichuPlayDetailsSource(tichuGames: TichuGameRepository): PlayDetailsSource = TichuPlayDetailsSource(tichuGames)

    @Bean
    fun recordTichuGame(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        tichuGames: TichuGameRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): RecordTichuGame = RecordTichuGameCommand(circles, circleAccessPolicy, players, plays, tichuGames, idGenerator, clock)
}
