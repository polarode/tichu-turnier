package turnier.application.usecase

import turnier.application.api.AdminInviteView
import turnier.application.api.AuthenticatedAdmin
import turnier.application.api.RevokeInvite
import turnier.application.api.toView
import turnier.domain.AdminInviteRepository
import turnier.domain.InviteId
import turnier.domain.InviteStatus
import turnier.vocabulary.InviteStatusConflictException
import turnier.vocabulary.NotFoundException
import org.springframework.transaction.annotation.Transactional

/**
 * A use case is a plain class implementing an inbound-port interface. It is wired
 * as a bean in [UseCaseConfiguration] — never annotated with @Service.
 *
 * Revocation is terminal: the link stops working on the next registration attempt and
 * cannot be un-revoked. Only a pending invite can be revoked.
 */
@Transactional
class RevokeInviteCommand(
    private val adminInvites: AdminInviteRepository,
) : RevokeInvite {

    override fun revoke(requester: AuthenticatedAdmin, inviteId: InviteId): AdminInviteView {
        requester.requireOwner()
        val invite = adminInvites.findById(inviteId)
            ?: throw NotFoundException("Invite not found")
        if (invite.status != InviteStatus.PENDING) {
            throw InviteStatusConflictException("Only a pending invite can be revoked")
        }
        return adminInvites.save(invite.copy(status = InviteStatus.REVOKED)).toView()
    }
}
