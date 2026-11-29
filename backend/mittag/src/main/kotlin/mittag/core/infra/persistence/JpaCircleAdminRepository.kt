package mittag.core.infra.persistence

import mittag.core.domain.AccountId
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleId
import java.time.Clock

/**
 * Driven adapter implementing [CircleAdminRepository] on Spring Data JPA and PostgreSQL. The
 * creation instant is taken from the injected clock, like every other timestamp in the app.
 */
class JpaCircleAdminRepository(
    private val springData: SpringDataCircleAdminRepository,
    private val clock: Clock,
) : CircleAdminRepository {

    override fun add(circleId: CircleId, accountId: AccountId) {
        springData.saveAndFlush(
            CircleAdminEntity(
                circleId = circleId.value,
                accountId = accountId.value,
                createdAt = clock.instant(),
            ),
        )
    }

    override fun isAdmin(circleId: CircleId, accountId: AccountId): Boolean =
        springData.existsByCircleIdAndAccountId(circleId.value, accountId.value)
}
