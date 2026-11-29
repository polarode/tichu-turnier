package mittag.core.infra.security

import auth.SessionCookieFactory
import mittag.core.domain.CIRCLE_SLUG_PATTERN
import mittag.core.vocabulary.NotFoundException
import java.time.Duration

/** The session cookie of a Circle's Shared Login. Each Circle has one, all named alike (mittag ADR 0004). */
internal const val CIRCLE_SESSION_COOKIE = "circle_session"

/**
 * Builds the Shared Login cookie of one Circle. Its path is `/api/circles/<slug>`, so the browser sends it
 * only to that Circle's API and one browser can hold several Circles' sessions. A slug never changes, so
 * the path stays stable for the cookie's whole life. A slug outside [CIRCLE_SLUG_PATTERN] never reaches a
 * cookie path: it is answered as not found.
 */
class CircleSessionCookies(
    private val secure: Boolean,
    private val ttl: Duration,
) {

    fun forSlug(slug: String): SessionCookieFactory {
        if (!CIRCLE_SLUG_PATTERN.matches(slug)) throw NotFoundException("No Circle with slug '$slug'")
        return SessionCookieFactory(CIRCLE_SESSION_COOKIE, secure, ttl, path = "/api/circles/$slug")
    }
}
