package turnier.infra.security

import turnier.application.api.AuthenticateSession
import turnier.application.api.AuthenticateTeamSession
import turnier.domain.PasswordHasher
import turnier.domain.SessionTokens
import turnier.infra.rest.web.SessionCookieFactory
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
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

/**
 * Wires the cryptography adapters behind the domain ports and the API-wide security
 * filter chain. Declared here rather than discovered, in keeping with the template's
 * explicit-@Bean rule.
 *
 * The chain is stateless (the session lives in an httpOnly cookie, not an HttpSession),
 * has no CSRF token (a cookie + restricted CORS + JSON-only API makes CSRF ineffective;
 * see the plan) and delegates authentication to [AdminSessionAuthenticationFilter].
 */
@Configuration
class SecurityConfiguration(
    // The CORS allowed origin; an empty value disables CORS registration entirely
    // (single-origin deploy, where same-origin requests need no CORS).
    @param:Value("\${app.frontend-url:}") private val frontendUrl: String,
) {

    @Bean
    fun passwordHasher(): PasswordHasher = BcryptPasswordHasher()

    @Bean
    fun sessionTokens(): SessionTokens = SecureSessionTokens()

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val source = UrlBasedCorsConfigurationSource()
        if (frontendUrl.isBlank()) return source

        val configuration = CorsConfiguration().apply {
            allowedOrigins = listOf(frontendUrl)
            allowedMethods = listOf("GET", "POST", "PUT", "DELETE", "OPTIONS")
            // JSON bodies carry a non-simple Content-Type, so preflight must allow it.
            allowedHeaders = listOf("Content-Type")
            allowCredentials = true
        }
        source.registerCorsConfiguration("/api/**", configuration)
        return source
    }

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        adminSessionCookieFactory: SessionCookieFactory,
        teamSessionCookieFactory: SessionCookieFactory,
        authenticateSession: AuthenticateSession,
        authenticateTeamSession: AuthenticateTeamSession,
        corsConfigurationSource: CorsConfigurationSource,
        objectMapper: ObjectMapper,
    ): SecurityFilterChain {
        val authenticationFilter = AdminSessionAuthenticationFilter(adminSessionCookieFactory, authenticateSession)
        val teamAuthenticationFilter = TeamSessionAuthenticationFilter(teamSessionCookieFactory, authenticateTeamSession)

        return http
            // Stateless cookie auth: no server-side HttpSession, no default logout handler.
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .logout { it.disable() }
            .csrf { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource) }
            .authorizeHttpRequests { authorize ->
                // Otherwise a failed request re-enters the chain and turns into a 401.
                authorize.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                // Session filters skip async re-dispatches; authorization already ran on the initial request.
                authorize.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                // Credential entry points only; refresh/logout validate their own cookie.
                authorize.requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/team/auth/exchange",
                ).permitAll()
                // Anonymous public reads (ADR 0008): GET only, under /api/public, ahead of
                // the admin catch-all below. Anything else under that prefix stays closed.
                authorize.requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                // Team endpoints accept only a team session — an admin session is
                // rejected here, before any controller runs.
                authorize.requestMatchers("/api/team/**")
                    .hasAuthority(TEAM_SESSION_AUTHORITY)
                // Deny by default: any future endpoint lands under /api and stays
                // protected unless deliberately opened above.
                authorize.requestMatchers("/api/**").hasAuthority(ADMIN_SESSION_AUTHORITY)
                // Everything outside the API namespace is public surface (ADR 0002).
                authorize.anyRequest().permitAll()
            }
            .exceptionHandling { exceptions ->
                exceptions.authenticationEntryPoint(ProblemDetailAuthenticationEntryPoint(objectMapper))
                exceptions.accessDeniedHandler(ProblemDetailAccessDeniedHandler(objectMapper))
            }
            // Must run before the anonymous filter, otherwise an anonymous token is
            // already in the context and the cookie would never be considered. The
            // team filter runs second, so an already-established admin authentication
            // is not overwritten.
            .addFilterBefore(authenticationFilter, AnonymousAuthenticationFilter::class.java)
            .addFilterBefore(teamAuthenticationFilter, AnonymousAuthenticationFilter::class.java)
            .build()
    }
}
