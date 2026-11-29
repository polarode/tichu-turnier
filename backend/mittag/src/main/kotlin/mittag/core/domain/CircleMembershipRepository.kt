package mittag.core.domain

/** Outbound port: persistence for [CircleMembership]. Implemented in `infra/persistence`. */
interface CircleMembershipRepository {

    fun save(membership: CircleMembership): CircleMembership
}
