package mittag.rebelprincess.application.usecase

import mittag.core.domain.Circle
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerRepository
import mittag.rebelprincess.application.api.RebelPrincessPlayProgress
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository

/**
 * The write side of a Rebel Princess Play: every command that changes a Play goes through here, so the Play is always loaded
 * under its row lock, changed, saved (the core Play and the Rebel Princess part together) and answered with its progress. A
 * change is a function of the Play and its Rebel Princess part; it may refuse with an exception before anything is saved.
 */
internal class RebelPrincessPlayStore(
    private val plays: PlayRepository,
    private val rebelPrincessPlays: RebelPrincessPlayRepository,
    private val players: PlayerRepository,
) {

    /** Changes the Play of [playId] in [circle] as [decide] says, and answers its progress. */
    fun change(
        circle: Circle,
        playId: PlayId,
        decide: (Play, RebelPrincessPlay) -> Pair<Play, RebelPrincessPlay>,
    ): RebelPrincessPlayProgress {
        val (play, rebelPrincessPlay) = lockedPlay(circle, playId)
        val (updatedPlay, updatedRebelPrincessPlay) = decide(play, rebelPrincessPlay)
        return save(updatedPlay, updatedRebelPrincessPlay)
    }

    /**
     * As [change], but [decide] may delete the Play instead: it answers null, and the Play's index row and its Rebel Princess
     * part are deleted, the Rebel Princess part first. The answer is then null too.
     */
    fun changeOrDelete(
        circle: Circle,
        playId: PlayId,
        decide: (Play, RebelPrincessPlay) -> Pair<Play, RebelPrincessPlay>?,
    ): RebelPrincessPlayProgress? {
        val (play, rebelPrincessPlay) = lockedPlay(circle, playId)
        val changed = decide(play, rebelPrincessPlay) ?: run {
            rebelPrincessPlays.delete(playId)
            plays.delete(playId)
            return null
        }
        return save(changed.first, changed.second)
    }

    /** The Play of [playId] in [circle] and its Rebel Princess part, read under the row lock; not found when there is none. */
    private fun lockedPlay(circle: Circle, playId: PlayId): Pair<Play, RebelPrincessPlay> =
        findRebelPrincessPlay(plays, circle, playId, rebelPrincessPlays::findForUpdate)

    private fun save(play: Play, rebelPrincessPlay: RebelPrincessPlay): RebelPrincessPlayProgress {
        plays.save(play)
        val saved = rebelPrincessPlays.save(rebelPrincessPlay)
        return rebelPrincessProgress(play, saved, players)
    }
}
