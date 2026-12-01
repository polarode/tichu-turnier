package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.CircleRepository
import mittag.core.domain.GameType
import mittag.core.domain.IdGenerator
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.CorrectRebelPrincessRound
import mittag.rebelprincess.application.api.DeleteRebelPrincessRound
import mittag.rebelprincess.application.api.GetRebelPrincessPlay
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import mittag.rebelprincess.domain.REBEL_PRINCESS
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

/**
 * The only place the Rebel Princess use cases are turned into beans, as in core's UseCaseConfiguration. Imported by
 * main/Application.kt, next to the Rebel Princess persistence and REST configurations.
 */
@Configuration
class RebelPrincessUseCaseConfiguration {

    /** Registers Rebel Princess's Game Type with core, which resolves a Play's `gameType` against the registered ones. */
    @Bean
    fun rebelPrincessGameType(): GameType = REBEL_PRINCESS

    @Bean
    fun startRebelPrincessPlay(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        rebelPrincessPlays: RebelPrincessPlayRepository,
        idGenerator: IdGenerator,
        clock: Clock,
    ): StartRebelPrincessPlay =
        StartRebelPrincessPlayCommand(circles, circleAccessPolicy, players, plays, rebelPrincessPlays, idGenerator, clock)

    @Bean
    fun recordRebelPrincessRound(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        rebelPrincessPlays: RebelPrincessPlayRepository,
        clock: Clock,
    ): RecordRebelPrincessRound =
        RecordRebelPrincessRoundCommand(circles, circleAccessPolicy, players, plays, rebelPrincessPlays, clock)

    @Bean
    fun correctRebelPrincessRound(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        rebelPrincessPlays: RebelPrincessPlayRepository,
        clock: Clock,
    ): CorrectRebelPrincessRound =
        CorrectRebelPrincessRoundCommand(circles, circleAccessPolicy, players, plays, rebelPrincessPlays, clock)

    @Bean
    fun deleteRebelPrincessRound(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        rebelPrincessPlays: RebelPrincessPlayRepository,
        clock: Clock,
    ): DeleteRebelPrincessRound =
        DeleteRebelPrincessRoundCommand(circles, circleAccessPolicy, players, plays, rebelPrincessPlays, clock)

    @Bean
    fun getRebelPrincessPlay(
        circles: CircleRepository,
        circleAccessPolicy: CircleAccessPolicy,
        players: PlayerRepository,
        plays: PlayRepository,
        rebelPrincessPlays: RebelPrincessPlayRepository,
    ): GetRebelPrincessPlay = GetRebelPrincessPlayCommand(circles, circleAccessPolicy, players, plays, rebelPrincessPlays)
}
