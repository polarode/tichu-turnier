package mittag.tichu.infra.rest

import mittag.tichu.application.api.AbandonTichuMatch
import mittag.tichu.application.api.CreateTichuMatch
import mittag.tichu.application.api.DrawTichuMatch
import mittag.tichu.application.api.GetTichuMatch
import mittag.tichu.application.api.RecordTichuGame
import mittag.tichu.application.api.RecordTichuMatchGame
import mittag.tichu.application.api.ReopenTichuMatch
import mittag.tichu.domain.MatchTotals
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.module.SimpleModule

/** The only place the Tichu driving adapters are turned into beans, as core's RestConfiguration does for core. */
@Configuration
class TichuRestConfiguration {

    /** Writes the totals of a Match's Play details as `[side0, side1]`, see [MatchTotalsSerializer]. */
    @Bean
    fun matchTotalsJson(): JsonMapperBuilderCustomizer = JsonMapperBuilderCustomizer { builder ->
        builder.addModule(SimpleModule().addSerializer(MatchTotals::class.java, MatchTotalsSerializer()))
    }

    @Bean
    fun tichuGameController(recordTichuGame: RecordTichuGame): TichuGameController = TichuGameController(recordTichuGame)

    @Bean
    fun tichuMatchController(
        createTichuMatch: CreateTichuMatch,
        getTichuMatch: GetTichuMatch,
        recordTichuMatchGame: RecordTichuMatchGame,
        abandonTichuMatch: AbandonTichuMatch,
        drawTichuMatch: DrawTichuMatch,
        reopenTichuMatch: ReopenTichuMatch,
    ): TichuMatchController = TichuMatchController(
        createTichuMatch, getTichuMatch, recordTichuMatchGame, abandonTichuMatch, drawTichuMatch, reopenTichuMatch,
    )
}
