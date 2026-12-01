package mittag.tichu.infra.persistence

import mittag.tichu.domain.TichuGameRepository
import mittag.tichu.domain.TichuMatchRepository
import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.jpa.repository.config.EnableJpaRepositories

/**
 * Wiring for the Tichu persistence adapter. Its own `@EnableJpaRepositories` and `@EntityScan` point at this package
 * only; core's [mittag.core.infra.persistence.PersistenceConfiguration] keeps its own, so core never names a game.
 */
@Configuration
@EnableJpaRepositories(basePackages = ["mittag.tichu.infra.persistence"])
@EntityScan(basePackages = ["mittag.tichu.infra.persistence"])
class TichuPersistenceConfiguration(
    private val springDataTichuGameRepository: SpringDataTichuGameRepository,
    private val springDataTichuGameSeatRepository: SpringDataTichuGameSeatRepository,
    private val springDataTichuMatchRepository: SpringDataTichuMatchRepository,
) {

    @Bean
    fun tichuGameRepository(): TichuGameRepository =
        JpaTichuGameRepository(springDataTichuGameRepository, springDataTichuGameSeatRepository)

    @Bean
    fun tichuMatchRepository(): TichuMatchRepository = JpaTichuMatchRepository(springDataTichuMatchRepository)
}
