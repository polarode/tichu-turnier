package mittag.core.infra.persistence

import mittag.core.domain.AccountRepository
import mittag.core.domain.AccountSessionRepository
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleMembershipRepository
import mittag.core.domain.CircleRepository
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import org.springframework.scheduling.annotation.EnableScheduling
import java.time.Clock

/**
 * Wiring for the persistence adapter. The repository ports are implemented by the JPA adapters
 * on PostgreSQL; the schema is created and migrated by Flyway.
 *
 * `@EnableJpaRepositories` and `@EntityScan` point Spring Data at this package, because the
 * application does no classpath scanning.
 */
@Configuration
@EnableScheduling
@EnableJpaRepositories(basePackages = ["mittag.core.infra.persistence"])
@EntityScan(basePackages = ["mittag.core.infra.persistence"])
class PersistenceConfiguration(
    private val springDataAccountRepository: SpringDataAccountRepository,
    private val springDataAccountSessionRepository: SpringDataAccountSessionRepository,
    private val springDataCircleRepository: SpringDataCircleRepository,
    private val springDataCircleAdminRepository: SpringDataCircleAdminRepository,
    private val springDataCircleSessionRepository: SpringDataCircleSessionRepository,
    private val springDataPlayerRepository: SpringDataPlayerRepository,
    private val springDataCircleMembershipRepository: SpringDataCircleMembershipRepository,
    private val springDataPlayRepository: SpringDataPlayRepository,
    private val springDataPlayParticipantRepository: SpringDataPlayParticipantRepository,
) {

    @Bean
    fun accountRepository(): AccountRepository = JpaAccountRepository(springDataAccountRepository)

    @Bean
    fun accountSessionRepository(): AccountSessionRepository =
        JpaAccountSessionRepository(springDataAccountSessionRepository)

    @Bean
    fun circleRepository(): CircleRepository = JpaCircleRepository(springDataCircleRepository)

    @Bean
    fun circleSessionRepository(): CircleSessionRepository =
        JpaCircleSessionRepository(springDataCircleSessionRepository)

    @Bean
    fun circleAdminRepository(clock: Clock): CircleAdminRepository =
        JpaCircleAdminRepository(springDataCircleAdminRepository, clock)

    @Bean
    fun playerRepository(): PlayerRepository = JpaPlayerRepository(springDataPlayerRepository)

    @Bean
    fun circleMembershipRepository(): CircleMembershipRepository =
        JpaCircleMembershipRepository(springDataCircleMembershipRepository)

    @Bean
    fun playRepository(): PlayRepository =
        JpaPlayRepository(springDataPlayRepository, springDataPlayParticipantRepository)

    @Bean
    fun idGenerator(): IdGenerator = UuidIdGenerator()

    @Bean
    fun expiredSessionSweeper(
        accountSessionRepository: AccountSessionRepository,
        circleSessionRepository: CircleSessionRepository,
        clock: Clock,
    ): ExpiredSessionSweeper = ExpiredSessionSweeper(accountSessionRepository, circleSessionRepository, clock)
}
