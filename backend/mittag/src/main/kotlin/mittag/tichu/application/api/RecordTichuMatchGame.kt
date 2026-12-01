package mittag.tichu.application.api

import mittag.core.domain.Actor
import mittag.core.domain.PlayId

/**
 * Inbound port: records one Game into the running Tichu Match [Command.playId] of the Circle with [Command.slug]. The
 * teams are those of a Standalone Game; Side 0 holds seats 0 and 1, Side 1 seats 2 and 3. A Player or Guest not yet in the
 * Match joins it from the next seat. Saving recomputes the totals and may end the Match. Refused unless the actor is a
 * Shared Login of that Circle, its Owner or its Circle Admin.
 */
interface RecordTichuMatchGame {

    fun record(command: Command): TichuMatchProgress

    data class Command(
        val actor: Actor,
        val slug: String,
        val playId: PlayId,
        val beschiss: Boolean,
        val teams: List<RecordTichuGame.Team>,
    )
}
