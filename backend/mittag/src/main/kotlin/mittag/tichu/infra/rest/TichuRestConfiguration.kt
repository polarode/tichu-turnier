package mittag.tichu.infra.rest

import mittag.tichu.application.api.RecordTichuGame
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The only place the Tichu driving adapters are turned into beans, as core's RestConfiguration does for core. */
@Configuration
class TichuRestConfiguration {

    @Bean
    fun tichuGameController(recordTichuGame: RecordTichuGame): TichuGameController = TichuGameController(recordTichuGame)
}
