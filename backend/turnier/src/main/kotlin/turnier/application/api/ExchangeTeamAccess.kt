package turnier.application.api

import turnier.domain.TeamId
import turnier.domain.TournamentId

/**
 * Inbound port (driving side). Exchanges a raw team access token (from the magic
 * link) for a team session. Unknown and revoked tokens fail with the same generic
 * rejection so nothing about a token's existence is disclosed; a link is
 * multi-use — both team members share it. A finished or published tournament does
 * not invalidate the link: it keeps granting read access.
 */
interface ExchangeTeamAccess {

    /**
     * [sourceIp] is the caller's address (from the web adapter); when present it
     * feeds the failed-exchange rate limiter. Null is allowed so non-web callers
     * and tests are never rate-limited.
     */
    fun exchange(rawToken: String, sourceIp: String? = null): IssuedTeamSession
}

/** The freshly issued team session: the raw token goes only into the httpOnly cookie. */
data class IssuedTeamSession(
    val teamId: TeamId,
    val tournamentId: TournamentId,
    val token: String,
    val expiresAt: java.time.Instant,
)