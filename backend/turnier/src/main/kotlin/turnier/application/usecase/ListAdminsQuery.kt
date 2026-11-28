package turnier.application.usecase

import turnier.application.api.AdminAccountView
import turnier.application.api.AuthenticatedAdmin
import turnier.application.api.ListAdmins
import turnier.application.api.toView
import turnier.domain.AdminStatus
import turnier.domain.AdminUserRepository
import turnier.vocabulary.InvalidFieldException

/**
 * A use case is a plain class implementing an inbound-port interface. It is wired
 * as a bean in [UseCaseConfiguration] — never annotated with @Service.
 */
class ListAdminsQuery(
    private val adminUsers: AdminUserRepository,
) : ListAdmins {

    override fun list(requester: AuthenticatedAdmin, status: String?): List<AdminAccountView> {
        // The role check precedes parsing the filter: the endpoint is owner-only, so a
        // non-owner is refused before its query is even looked at.
        requester.requireOwner()
        val filter = status?.let(::parseStatus)
        val accounts = filter?.let { adminUsers.findAllByStatus(it) } ?: adminUsers.findAll()
        return accounts.map { it.toView() }
    }

    /** Lenient on case, strict on the vocabulary, field-anchored like other bad input. */
    private fun parseStatus(raw: String): AdminStatus =
        AdminStatus.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: throw InvalidFieldException("status", "Unknown admin status: $raw")
}
