package mittag.rebelprincess.domain

import mittag.core.domain.GameType
import mittag.core.domain.PlayId
import mittag.core.vocabulary.PlayStateException

/** The Game Type id of Rebel Princess, as stored on its [mittag.core.domain.Play]. */
const val REBEL_PRINCESS_GAME_TYPE = "REBEL_PRINCESS"

/** The Game Type of Rebel Princess: the bean that registers it with core. */
val REBEL_PRINCESS: GameType = GameType(REBEL_PRINCESS_GAME_TYPE)

/** The state of a [RebelPrincessPlay] (glossary: Rebel Princess Play): running, finished by the table, or abandoned. */
enum class RebelPrincessPlayStatus { RUNNING, FINISHED, ABANDONED }

/**
 * A Rebel Princess Play (glossary: Rebel Princess Play, ADR 0003), the Rebel Princess part of a Play: its [status] and its
 * [rounds] in number order. The Play's seats and times are core's [mittag.core.domain.Play] with the same [playId]. Kept as
 * a plain value; the use cases store it.
 */
data class RebelPrincessPlay(
    val playId: PlayId,
    val status: RebelPrincessPlayStatus,
    val rounds: List<RecordedRound>,
) {

    /** Throws [mittag.core.vocabulary.PlayStateException] unless the Play is running, so a Round can be recorded into it. */
    fun requireRunning() {
        if (status != RebelPrincessPlayStatus.RUNNING) {
            throw PlayStateException(
                "The Rebel Princess Play is ${status.name.lowercase()}, so it takes no more Rounds",
            )
        }
    }
}
