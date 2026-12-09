package mittag.rebelprincess.domain

import mittag.core.domain.GameType
import mittag.core.domain.PlayId
import mittag.core.vocabulary.PlayStateException
import java.time.Instant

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

    /**
     * The Play with a Round added at the end: numbered one after the Rounds it has, with the [card], [seats],
     * [beschiss] and [recordedAt].
     */
    fun withRoundAdded(card: RoundCard, seats: List<RoundSeat>, beschiss: Boolean, recordedAt: Instant): RebelPrincessPlay =
        copy(
            rounds = rounds + RecordedRound(
                number = rounds.size + 1, card = card, recordedAt = recordedAt, beschiss = beschiss, seats = seats,
            ),
        )

    /** The Round numbered [number], or null when the Play has none with that number. */
    fun roundNumbered(number: Int): RecordedRound? = rounds.firstOrNull { it.number == number }

    /** The Play with its Round of the same number as [round] replaced by [round]; the other Rounds stay as they are. */
    fun withRoundReplaced(round: RecordedRound): RebelPrincessPlay =
        copy(rounds = rounds.map { if (it.number == round.number) round else it })

    /** The Play with the Round numbered [number] removed. The Rounds after it move down one number, so the numbers stay 1 to n. */
    fun withoutRound(number: Int): RebelPrincessPlay = copy(
        rounds = rounds.filter { it.number != number }.sortedBy { it.number }
            .mapIndexed { index, round -> round.copy(number = index + 1) },
    )

    /** Throws [PlayStateException] unless the Play is running, so a Round can be recorded, corrected or deleted in it. */
    fun requireRunning() {
        if (status != RebelPrincessPlayStatus.RUNNING) {
            throw PlayStateException("The Rebel Princess Play is ${status.name.lowercase()}, so it takes no more Rounds")
        }
    }

    /** The Play finished by the table: it needs to be running and to have at least one Round. */
    fun finish(): RebelPrincessPlay {
        requireRunning()
        if (rounds.isEmpty()) {
            throw PlayStateException("A Rebel Princess Play needs at least one Round before it can be finished")
        }
        return copy(status = RebelPrincessPlayStatus.FINISHED)
    }

    /** The Play ended without a finish, with the Rounds it has: it needs to be running. */
    fun abandon(): RebelPrincessPlay {
        requireRunning()
        return copy(status = RebelPrincessPlayStatus.ABANDONED)
    }

    /** The Play running again, its Rounds kept: it needs to be finished or abandoned. */
    fun reopen(): RebelPrincessPlay {
        if (status == RebelPrincessPlayStatus.RUNNING) {
            throw PlayStateException("The Rebel Princess Play is running already, so it cannot be reopened")
        }
        return copy(status = RebelPrincessPlayStatus.RUNNING)
    }
}
