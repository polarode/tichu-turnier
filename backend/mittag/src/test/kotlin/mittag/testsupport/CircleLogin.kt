package mittag.testsupport

import jakarta.servlet.http.Cookie
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID

/** The cookie of a Circle's Shared Login session (mittag ADR 0004); its path is `/api/circles/<slug>`. */
const val CIRCLE_SESSION_COOKIE = "circle_session"

/**
 * Posts a Shared Login through the real endpoint. Each call sends its own `X-Forwarded-For` by default,
 * so the per-IP Circle login limiter (shared by the whole cached context) never counts one test against
 * another. [previous] is the Circle cookie the browser already holds, if any.
 */
fun MockMvc.loginToCircle(
    slug: String,
    password: String,
    ip: String = "client-${UUID.randomUUID()}",
    previous: Cookie? = null,
): ResultActions = perform(
    post("/api/circles/$slug/login")
        .header("X-Forwarded-For", ip)
        .apply { previous?.let { cookie(it) } }
        .contentType(MediaType.APPLICATION_JSON)
        .content("""{"password":"$password"}"""),
)

/** The Circle session cookie a Shared Login response set, ready to send on the next request to that Circle. */
fun MvcResult.circleSessionCookie(): Cookie {
    val token = setCookieHeader().substringAfter("$CIRCLE_SESSION_COOKIE=").substringBefore(';')
    return Cookie(CIRCLE_SESSION_COOKIE, token)
}

/** Logs into a Circle with its Shared Login password and returns the session cookie; fails unless it is 200. */
fun MockMvc.circleSession(slug: String, password: String): Cookie =
    loginToCircle(slug, password).andExpect(status().isOk).andReturn().circleSessionCookie()
