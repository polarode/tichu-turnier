package mittag.core.infra.security

import auth.SessionCookieFactory
import mittag.core.application.api.AuthenticateCircleSession
import mittag.core.application.api.AuthenticateSession
import mittag.core.domain.PasswordHasher
import mittag.core.domain.SessionTokens
import tools.jackson.databind.ObjectMapper
import jakarta.servlet.DispatcherType
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter
import java.time.Duration

/**
 * The session cookie of an account login, on `Path=/`. The Shared Login cookies of the Circles sit beside
 * it on their own paths and are built by [CircleSessionCookies] (mittag ADR 0004).
 */
internal const val ACCOUNT_SESSION_COOKIE = "account_session"

/**
 * Wires the cryptography adapters behind the domain ports and the API-wide security filter chain.
 *
 * The chain is stateless: the session lives in an httpOnly cookie, not an HttpSession. It has no
 * CSRF token, because the cookie is SameSite=Lax and the API accepts only JSON, the same stance
 * turnier takes. Authentication is delegated to two filters that run in order: the account filter, then
 * [CircleSessionAuthenticationFilter], which only fills in when no Account authenticated the request. The chain
 * is deny-by-default under `/api`, and everything outside `/api` is left to the container (ADR 0002).
 */
@Configuration
class SecurityConfiguration(
    @param:Value("\${app.auth.cookie-secure}") private val cookieSecure: Boolean,
    @param:Value("\${app.auth.session-ttl}") private val sessionTtl: Duration,
    @param:Value("\${app.auth.circle-session-ttl}") private val circleSessionTtl: Duration,
) {

    @Bean
    fun passwordHasher(): PasswordHasher = BcryptPasswordHasherAdapter()

    @Bean
    fun sessionTokens(): SessionTokens = SecureSessionTokensAdapter()

    @Bean
    fun accountSessionCookieFactory(): SessionCookieFactory =
        SessionCookieFactory(ACCOUNT_SESSION_COOKIE, cookieSecure, sessionTtl)

    @Bean
    fun circleSessionCookies(): CircleSessionCookies = CircleSessionCookies(cookieSecure, circleSessionTtl)

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        accountSessionCookieFactory: SessionCookieFactory,
        authenticateSession: AuthenticateSession,
        authenticateCircleSession: AuthenticateCircleSession,
        circleSessionCookies: CircleSessionCookies,
        objectMapper: ObjectMapper,
    ): SecurityFilterChain {
        val authenticationFilter = AccountSessionAuthenticationFilter(accountSessionCookieFactory, authenticateSession)
        val circleAuthenticationFilter = CircleSessionAuthenticationFilter(circleSessionCookies, authenticateCircleSession)

        return http
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .logout { it.disable() }
            .csrf { it.disable() }
            .authorizeHttpRequests { authorize ->
                // Otherwise a failed request re-enters the chain and turns into a 401.
                authorize.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                // Session filters skip async re-dispatches; authorization already ran on the initial request.
                authorize.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                // Login and logout validate their own input and cookie; the liveness probe is public.
                authorize.requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout").permitAll()
                // A Shared Login is anonymous by design: the Circle's password is what it checks.
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/login", "/api/circles/*/logout").permitAll()
                // The use case answers 404 before 401, and decides the access, so a Circle read is open to the filter chain.
                authorize.requestMatchers(HttpMethod.GET, "/api/circles/*").permitAll()
                authorize.requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                // The Players of a Circle: a Shared Login of that Circle may read and add them, as may an account
                // session; the use case decides which Circle. Every other Circle write stays Account-only.
                authorize.requestMatchers(HttpMethod.GET, "/api/circles/*/players")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/players")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                // The latest Play of a Game Type in a Circle: the same two session kinds as its Players; the use case decides.
                authorize.requestMatchers(HttpMethod.GET, "/api/circles/*/plays/latest")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                // The recent Plays of a Circle: the same two session kinds as its latest Play; the use case decides.
                authorize.requestMatchers(HttpMethod.GET, "/api/circles/*/plays/recent")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                // The running Plays of a Circle: the same two session kinds as its recent Plays; the use case decides.
                authorize.requestMatchers(HttpMethod.GET, "/api/circles/*/plays/running")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                // The Tichu Games of a Circle: the same two session kinds as its Players; the use case decides the Circle.
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/tichu/games")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                // The Tichu Matches of a Circle: the same two session kinds as its Tichu Games; the use cases decide the Circle.
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/tichu/matches")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(HttpMethod.GET, "/api/circles/*/tichu/matches/*")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(
                    HttpMethod.POST,
                    "/api/circles/*/tichu/matches/*/games",
                    "/api/circles/*/tichu/matches/*/abandon",
                    "/api/circles/*/tichu/matches/*/draw",
                ).hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                // The Rebel Princess Plays of a Circle: the same two session kinds as its Tichu Matches; the use cases decide the Circle.
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/rebel-princess/plays")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(HttpMethod.GET, "/api/circles/*/rebel-princess/plays/*")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/rebel-princess/plays/*/rounds")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(HttpMethod.PUT, "/api/circles/*/rebel-princess/plays/*/rounds/*")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(HttpMethod.DELETE, "/api/circles/*/rebel-princess/plays/*/rounds/*")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/rebel-princess/plays/*/finish", "/api/circles/*/rebel-princess/plays/*/discard")
                    .hasAnyAuthority(ACCOUNT_SESSION_AUTHORITY, CIRCLE_SESSION_AUTHORITY)
                // Reopen is Owner-only: the use case checks the Owner, so the chain admits only an account session.
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/rebel-princess/plays/*/reopen")
                    .hasAuthority(ACCOUNT_SESSION_AUTHORITY)
                // Reopen is Owner-only: the use case checks the Owner, so the chain admits only an account session.
                authorize.requestMatchers(HttpMethod.POST, "/api/circles/*/tichu/matches/*/reopen")
                    .hasAuthority(ACCOUNT_SESSION_AUTHORITY)
                // Deny by default: every other API route needs an account session.
                authorize.requestMatchers("/api/**").hasAuthority(ACCOUNT_SESSION_AUTHORITY)
                // Outside the API namespace the container serves what it has; unknown paths stay 404.
                authorize.anyRequest().permitAll()
            }
            .exceptionHandling { exceptions ->
                exceptions.authenticationEntryPoint(ProblemDetailAuthenticationEntryPoint(objectMapper))
                exceptions.accessDeniedHandler(ProblemDetailAccessDeniedHandler(objectMapper))
            }
            // Must run before the anonymous filter, otherwise an anonymous token is already in the
            // context and the cookie would never be considered.
            .addFilterBefore(authenticationFilter, AnonymousAuthenticationFilter::class.java)
            // The circle filter runs after the account filter, so an Account wins. Its order number equals the
            // anonymous filter's; it still runs first only because it is registered earlier (a stable sort), and
            // CircleSharedLoginIntegrationTest fails if that ever changes.
            .addFilterAfter(circleAuthenticationFilter, AccountSessionAuthenticationFilter::class.java)
            .build()
    }
}
