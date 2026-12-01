package mittag.core.application.api

import mittag.core.domain.Actor

/**
 * Inbound port: the Plays of any Game Type in the Circle with [slug] that are still in progress (finishedAt null), most
 * recent activity first, with no limit. Each carries the details its Game Type contributes (null when none does), as
 * [GetRecentPlays] does. Allowed for a Shared Login of that Circle, the Owner and its Circle Admins; anyone else is
 * forbidden.
 */
interface GetRunningPlays {

    fun running(actor: Actor, slug: String): List<PlayListItem>
}
