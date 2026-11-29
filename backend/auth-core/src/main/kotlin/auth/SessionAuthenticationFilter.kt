package auth

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Turns a session cookie into a Spring Security authentication before the authorization
 * decision runs. The filter never rejects on its own: an absent or invalid cookie leaves the
 * request unauthenticated, and the chain's entry point answers. Each app subclasses it per
 * session kind, passing its own cookie, token authenticator and granted authority. The cookie
 * factory is chosen per request by [sessionCookieFor] (for example by a path segment), and
 * null means the request carries no such session, so the filter skips it.
 *
 * Hook: [shouldAuthenticate] decides whether this request is considered at all. The default
 * skips requests that already carry an authentication, so an established authentication is
 * kept. A subclass that must replace an existing authentication for some requests overrides
 * it. The cookie is only read and looked up when the hook returns true.
 *
 * On success the security context gets a [UsernamePasswordAuthenticationToken] with the
 * principal, no credentials, and one [SimpleGrantedAuthority] built from [authority]. If the
 * authenticator reports [SessionAuthentication.renewed], the response also gets a fresh
 * `Set-Cookie` for the same token (same max-age as a new session), so the browser's expiry
 * follows the server's sliding window. The filter chain always continues.
 */
abstract class SessionAuthenticationFilter<P : Any>(
    private val sessionCookieFor: (HttpServletRequest) -> SessionCookieFactory?,
    private val authenticator: SessionAuthenticator<P>,
    private val authority: String,
) : OncePerRequestFilter() {

    /** A filter whose requests all use the same [sessionCookie]. */
    constructor(
        sessionCookie: SessionCookieFactory,
        authenticator: SessionAuthenticator<P>,
        authority: String,
    ) : this({ sessionCookie }, authenticator, authority)

    /**
     * Whether the request should be considered for session authentication. Defaults to
     * "the security context holds no authentication yet".
     */
    protected open fun shouldAuthenticate(request: HttpServletRequest): Boolean =
        SecurityContextHolder.getContext().authentication == null

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        if (shouldAuthenticate(request)) {
            sessionCookieFor(request)?.let { sessionCookie ->
                sessionCookie.read(request)?.let { token ->
                    authenticator.authenticate(token)?.let { session ->
                        SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken(
                            session.principal,
                            null,
                            listOf(SimpleGrantedAuthority(authority)),
                        )
                        if (session.renewed) {
                            response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.session(token).toString())
                        }
                    }
                }
            }
        }
        filterChain.doFilter(request, response)
    }
}
