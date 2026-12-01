package mittag.core.application.api

import mittag.core.domain.Actor

/**
 * Inbound port: the last finished Plays of any Game Type in the Circle with [slug], newest activity first, each with the
 * details its Game Type contributes (null when none does). A Play still in progress is left out; see [GetRunningPlays].
 * Allowed for a Shared Login of that Circle, the Owner and its Circle Admins; anyone else is forbidden.
 */
interface GetRecentPlays {

    fun recent(actor: Actor, slug: String): List<PlayListItem>
}
