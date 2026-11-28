package turnier.application.usecase

import auth.FailedAttemptLimiter
import turnier.application.api.ExchangeTeamAccess
import turnier.application.api.IssuedTeamSession
import turnier.domain.SessionTokens
import turnier.domain.Team
import turnier.domain.TeamRepository
import turnier.domain.TeamTokenRepository
import turnier.domain.TournamentRepository
import turnier.vocabulary.TeamAccessException
import java.time.Clock

/**
 * Exchanges a raw team access token for a team session (Phase 5).
 *
 * The token is validated by digest only; every rejection path — unknown token,
 * revoked token, team gone (or its tournament gone) — throws the same generic
 * [TeamAccessException], so a caller cannot learn whether a guessed token ever
 * existed. There is deliberately no distinct code for any of these cases. The link
 * outlives the tournament's finish: after completion or publication it still
 * grants read access, while the write use cases refuse with TOURNAMENT_NOT_ACTIVE.
 * A valid link is multi-use — both team members may exchange it, each receiving
 * their own team session.
 *
 * Failed attempts are counted per source IP by [FailedAttemptLimiter] (#26); a
 * blocked source is rejected before the token is even looked at, with exactly the
 * same generic error — being rate-limited discloses nothing about a token.
 */
class ExchangeTeamAccessCommand(
    private val teamTokens: TeamTokenRepository,
    private val teamRepository: TeamRepository,
    private val tournamentRepository: TournamentRepository,
    private val sessionTokens: SessionTokens,
    private val teamSessionIssuer: TeamSessionIssuer,
    private val rateLimiter: FailedAttemptLimiter,
    private val clock: Clock,
) : ExchangeTeamAccess {

    override fun exchange(rawToken: String, sourceIp: String?): IssuedTeamSession {
        // A blocked source gets the generic rejection without any token lookup.
        if (sourceIp != null && rateLimiter.isBlocked(sourceIp)) throw rejected()

        val token = try {
            validate(rawToken)
        } catch (ex: TeamAccessException) {
            sourceIp?.let { rateLimiter.registerFailure(it) }
            throw ex
        }
        sourceIp?.let { rateLimiter.registerSuccess(it) }
        return teamSessionIssuer.issue(token, clock.instant())
    }

    private fun validate(rawToken: String): Team {
        val token = teamTokens.findByTokenHash(sessionTokens.hash(rawToken))
            ?: throw rejected()
        if (token.isRevoked()) throw rejected()

        // The secret has been validated, so the unscoped team lookup is safe here:
        // it resolves the token's own team only.
        val team = teamRepository.findById(token.teamId) ?: throw rejected()
        tournamentRepository.findById(team.tournamentId) ?: throw rejected()
        return team
    }

    private fun rejected() = TeamAccessException("This access link is not valid")
}