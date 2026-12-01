package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.DeleteRebelPrincessRound
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Deletes one Round of a running Rebel Princess Play: checks the Circle and the actor's access, then, under the Play's row
 * lock, that the Play is running and has a Round with the number given. The Rounds after it move down one number, so the
 * numbers stay 1 to n. The Play's participants stay as they are, as seats are append-only; its last activity moves to now.
 * The Play and its Rounds are saved in one transaction.
 */
@Transactional
class DeleteRebelPrincessRoundCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
    private val clock: Clock,
) : DeleteRebelPrincessRound {

    override fun delete(actor: Actor, slug: String, playId: PlayId, number: Int): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, actor, slug)
        val (play, rebelPrincessPlay) = findRebelPrincessPlay(plays, rebelPrincessPlays, circle, playId, forUpdate = true)
        rebelPrincessPlay.requireRunning()
        rebelPrincessPlay.roundOrNotFound(number)

        val now = clock.storedNow()
        val updatedPlay = play.copy(lastActivityAt = now)
        plays.save(updatedPlay)
        val updatedRebelPrincessPlay = rebelPrincessPlays.save(rebelPrincessPlay.withoutRound(number))
        return rebelPrincessProgress(updatedPlay, updatedRebelPrincessPlay, players)
    }
}
