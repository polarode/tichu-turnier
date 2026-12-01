package mittag.rebelprincess.application.usecase

import mittag.core.application.usecase.CircleAccessPolicy
import mittag.core.domain.Actor
import mittag.core.domain.CircleRepository
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.GetRebelPrincessPlay
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.domain.RebelPrincessPlayRepository

/** The progress of a Rebel Princess Play, read for the actor's Circle as [rebelPrincessProgress] builds it. */
class GetRebelPrincessPlayCommand(
    private val circles: CircleRepository,
    private val policy: CircleAccessPolicy,
    private val players: PlayerRepository,
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
) : GetRebelPrincessPlay {

    override fun progress(actor: Actor, slug: String, playId: PlayId): RebelPrincessPlayProgress {
        val circle = policy.circleFor(circles, actor, slug)
        val (play, rebelPrincessPlay) = findRebelPrincessPlay(plays, circle, playId, rebelPrincessPlays::find)
        return rebelPrincessProgress(play, rebelPrincessPlay, players)
    }
}
