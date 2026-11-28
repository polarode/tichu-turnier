package turnier.application.usecase

import turnier.application.api.AuthenticatedAdmin
import turnier.application.api.CreateInvite
import turnier.application.api.IssuedInvite
import turnier.application.api.toView
import turnier.domain.AdminInvite
import turnier.domain.AdminInviteRepository
import turnier.domain.IdGenerator
import turnier.domain.InviteId
import turnier.domain.InviteStatus
import turnier.domain.SessionTokens
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration

/**
 * A use case is a plain class implementing an inbound-port interface. It is wired
 * as a bean in [UseCaseConfiguration] — never annotated with @Service.
 *
 * Issuance generates a high-entropy token through the [SessionTokens] port and persists
 * only its hash, returning the raw token once.
 */
@Transactional
class CreateInviteCommand(
    private val adminInvites: AdminInviteRepository,
    private val sessionTokens: SessionTokens,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val inviteTtl: Duration,
) : CreateInvite {

    override fun create(requester: AuthenticatedAdmin, request: CreateInvite.CreateInviteRequest): IssuedInvite {
        requester.requireOwner()
        val now = clock.instant()
        val rawToken = sessionTokens.generate()
        val invite = adminInvites.save(
            AdminInvite(
                id = InviteId(idGenerator.newId()),
                label = request.label.trim(),
                tokenHash = sessionTokens.hash(rawToken),
                status = InviteStatus.PENDING,
                createdBy = requester.adminUserId,
                createdAt = now,
                expiresAt = now.plus(inviteTtl),
            ),
        )
        return IssuedInvite(invite = invite.toView(), token = rawToken)
    }
}
