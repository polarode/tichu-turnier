package mittag.rebelprincess.application.usecase

import mittag.core.domain.PlayId
import mittag.rebelprincess.domain.RebelPrincessPlay
import mittag.rebelprincess.domain.RebelPrincessPlayRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Keeps the Rebel Princess Plays by Play id; a save replaces the Play of that id. */
internal class InMemoryRebelPrincessPlayRepository : RebelPrincessPlayRepository {

    private val plays = LinkedHashMap<String, RebelPrincessPlay>()

    /** Every Play as last saved, in the order their Plays were first saved. */
    val saved: List<RebelPrincessPlay> get() = plays.values.toList()

    override fun save(play: RebelPrincessPlay): RebelPrincessPlay {
        plays[play.playId.value] = play
        return play
    }

    override fun find(playId: PlayId): RebelPrincessPlay? = plays[playId.value]

    override fun findForUpdate(playId: PlayId): RebelPrincessPlay? = plays[playId.value]

    override fun findByPlayIds(playIds: Collection<PlayId>): List<RebelPrincessPlay> =
        playIds.mapNotNull { plays[it.value] }

    override fun delete(playId: PlayId) {
        plays.remove(playId.value)
    }
}

/** A clock whose instant the test moves by hand. */
internal class StepClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = now
}
