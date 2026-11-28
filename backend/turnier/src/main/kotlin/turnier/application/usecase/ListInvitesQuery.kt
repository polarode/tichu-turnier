package turnier.application.usecase

import turnier.application.api.AdminInviteView
import turnier.application.api.AuthenticatedAdmin
import turnier.application.api.ListInvites
import turnier.application.api.toView
import turnier.domain.AdminInviteRepository

/**
 * A use case is a plain class implementing an inbound-port interface. It is wired
 * as a bean in [UseCaseConfiguration] — never annotated with @Service.
 */
class ListInvitesQuery(
    private val adminInvites: AdminInviteRepository,
) : ListInvites {

    override fun list(requester: AuthenticatedAdmin): List<AdminInviteView> {
        requester.requireOwner()
        return adminInvites.findAll().map { it.toView() }
    }
}
