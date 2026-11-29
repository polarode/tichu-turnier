package mittag.core.domain

/** Outbound port: the Circle Admin rows, one per Account that manages a Circle. Implemented in `infra/persistence`. */
interface CircleAdminRepository {

    fun add(circleId: CircleId, accountId: AccountId)

    fun isAdmin(circleId: CircleId, accountId: AccountId): Boolean
}
