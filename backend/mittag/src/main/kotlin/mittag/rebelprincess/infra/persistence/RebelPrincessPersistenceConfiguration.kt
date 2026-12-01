package mittag.rebelprincess.infra.persistence

import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.jpa.repository.config.EnableJpaRepositories

/**
 * Wiring for the Rebel Princess persistence adapter. Its own `@EnableJpaRepositories` and `@EntityScan` point at this
 * package only; core's [mittag.core.infra.persistence.PersistenceConfiguration] keeps its own, so core never names a game.
 */
@Configuration
@EnableJpaRepositories(basePackages = ["mittag.rebelprincess.infra.persistence"])
@EntityScan(basePackages = ["mittag.rebelprincess.infra.persistence"])
class RebelPrincessPersistenceConfiguration(
    private val springDataRebelPrincessPlayRepository: SpringDataRebelPrincessPlayRepository,
    private val springDataRebelPrincessRoundRepository: SpringDataRebelPrincessRoundRepository,
    private val springDataRebelPrincessRoundSeatRepository: SpringDataRebelPrincessRoundSeatRepository,
) {

    @Bean
    fun rebelPrincessPlayRepository(): RebelPrincessPlayRepository = JpaRebelPrincessPlayRepository(
        springDataRebelPrincessPlayRepository,
        springDataRebelPrincessRoundRepository,
        springDataRebelPrincessRoundSeatRepository,
    )
}
