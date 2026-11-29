package mittag.core.application.usecase

import mittag.core.application.api.AddPlayer
import mittag.core.domain.Actor
import mittag.core.domain.CircleMembership
import mittag.core.domain.CircleMembershipRepository
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.Player
import mittag.core.domain.PlayerId
import mittag.core.domain.PlayerRepository
import mittag.core.domain.playerNameKey
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.PlayerNameTakenException
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Checks the Circle and the actor's access first, then the name, then refuses a name already taken in any
 * Circle, and stores the Player with its Circle Membership in one transaction.
 */
@Transactional
class AddPlayerCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val memberships: CircleMembershipRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : AddPlayer {

    override fun add(actor: Actor, slug: String, name: String?): Player {
        val circle = circles.findBySlug(slug)
            ?: throw NotFoundException("No Circle with slug '$slug'")
        policy.require(actor, circle)
        val normalized = PlayerNameValidator.name(name)
        if (players.existsByNameKey(playerNameKey(normalized))) {
            throw PlayerNameTakenException("A Player named '$normalized' already exists")
        }

        val player = players.save(Player(PlayerId(idGenerator.newId()), normalized, clock.instant()))
        memberships.save(CircleMembership(circle.id, player.id))
        return player
    }
}
