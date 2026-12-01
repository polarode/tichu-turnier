package mittag.rebelprincess.infra.rest

import mittag.rebelprincess.application.api.CorrectRebelPrincessRound
import mittag.rebelprincess.application.api.DeleteRebelPrincessRound
import mittag.rebelprincess.application.api.DiscardRebelPrincessPlay
import mittag.rebelprincess.application.api.FinishRebelPrincessPlay
import mittag.rebelprincess.application.api.GetRebelPrincessPlay
import mittag.rebelprincess.application.api.RecordRebelPrincessRound
import mittag.rebelprincess.application.api.ReopenRebelPrincessPlay
import mittag.rebelprincess.application.api.StartRebelPrincessPlay
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The only place the Rebel Princess driving adapters are turned into beans, as core's RestConfiguration does for core. */
@Configuration
class RebelPrincessRestConfiguration {

    @Bean
    fun rebelPrincessPlayController(
        startRebelPrincessPlay: StartRebelPrincessPlay,
        getRebelPrincessPlay: GetRebelPrincessPlay,
        recordRebelPrincessRound: RecordRebelPrincessRound,
        correctRebelPrincessRound: CorrectRebelPrincessRound,
        deleteRebelPrincessRound: DeleteRebelPrincessRound,
        finishRebelPrincessPlay: FinishRebelPrincessPlay,
        discardRebelPrincessPlay: DiscardRebelPrincessPlay,
        reopenRebelPrincessPlay: ReopenRebelPrincessPlay,
    ): RebelPrincessPlayController = RebelPrincessPlayController(
        startRebelPrincessPlay,
        getRebelPrincessPlay,
        recordRebelPrincessRound,
        correctRebelPrincessRound,
        deleteRebelPrincessRound,
        finishRebelPrincessPlay,
        discardRebelPrincessPlay,
        reopenRebelPrincessPlay,
    )
}
