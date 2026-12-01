package mittag.tichu.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.CircleRepository
import mittag.core.domain.GameType
import mittag.core.domain.PlayDetailsSource
import mittag.core.domain.IdGenerator
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.tichu.application.api.AbandonTichuMatch
import mittag.tichu.application.api.CreateTichuMatch
import mittag.tichu.application.api.DrawTichuMatch
import mittag.tichu.application.api.ReopenTichuMatch
import mittag.tichu.application.api.GetTichuMatch
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.RecordTichuMatchGame
import mittag.tichu.domain.TICHU
import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatchRepository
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
    fun tichuPlayDetailsSource(tichuGames: TichuGameRepository, tichuMatches: TichuMatchRepository): PlayDetailsSource =
        TichuPlayDetailsSource(tichuGames, tichuMatches)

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

    @Bean
    fun createTichuMatch(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        tichuMatches: TichuMatchRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): CreateTichuMatch =
        CreateTichuMatchCommand(circles, circleAccessPolicy, players, plays, tichuMatches, idGenerator, clock)

    @Bean
    fun recordTichuMatchGame(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        tichuMatches: TichuMatchRepository,
        tichuGames: TichuGameRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): RecordTichuMatchGame = RecordTichuMatchGameCommand(
        circles, circleAccessPolicy, players, plays, tichuMatches, tichuGames, idGenerator, clock,
    )

    @Bean
    fun getTichuMatch(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        tichuMatches: TichuMatchRepository,
        tichuGames: TichuGameRepository,
    ): GetTichuMatch = GetTichuMatchCommand(circles, circleAccessPolicy, players, plays, tichuMatches, tichuGames)

    @Bean
    fun abandonTichuMatch(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        tichuMatches: TichuMatchRepository,
        tichuGames: TichuGameRepository,
        clock: Clock,
    ): AbandonTichuMatch =
        AbandonTichuMatchCommand(circles, circleAccessPolicy, players, plays, tichuMatches, tichuGames, clock)

    @Bean
    fun drawTichuMatch(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        tichuMatches: TichuMatchRepository,
        tichuGames: TichuGameRepository,
        clock: Clock,
    ): DrawTichuMatch = DrawTichuMatchCommand(circles, circleAccessPolicy, players, plays, tichuMatches, tichuGames, clock)

    @Bean
    fun reopenTichuMatch(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        tichuMatches: TichuMatchRepository,
        tichuGames: TichuGameRepository,
    ): ReopenTichuMatch = ReopenTichuMatchCommand(circles, circleAccessPolicy, players, plays, tichuMatches, tichuGames)
}
