package mittag.testsupport

import jakarta.servlet.http.Cookie
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID

/** The configured Owner the real bootstrap creates at startup. */
const val OWNER_EMAIL = "owner@example.com"
const val OWNER_PASSWORD = "owner-secret-pw"

/** A bcrypt hash (cost 10) of [OWNER_PASSWORD], generated with spring-security-crypto. */
const val OWNER_HASH = "\$2a\$10\$rnIATeBssUsbHpXcr2RCZugAW8epcZL1L1gWGNHnSem7juqS/ycDi"

/** `@SpringBootTest(properties = [...])` entries that configure the Owner, for any test that logs in. */
const val OWNER_EMAIL_PROPERTY = "app.auth.owner.email=$OWNER_EMAIL"
const val OWNER_HASH_PROPERTY = "app.auth.owner.password-hash=$OWNER_HASH"

const val SESSION_COOKIE = "account_session"

/**
 * Posts a login through the real endpoint. Each call sends its own `X-Forwarded-For` by default, so
 * the per-IP login limiter (shared by the whole cached context) never counts one test against another.
 */
fun MockMvc.loginAs(
    email: String = OWNER_EMAIL,
    password: String = OWNER_PASSWORD,
    ip: String = "client-${UUID.randomUUID()}",
    previous: Cookie? = null,
): ResultActions = perform(
    post("/api/auth/login")
        .header("X-Forwarded-For", ip)
        .apply { previous?.let { cookie(it) } }
        .contentType(MediaType.APPLICATION_JSON)
        .content("""{"email":"$email","password":"$password"}"""),
)

/** The raw `Set-Cookie` header of a response; fails if there is none. */
fun MvcResult.setCookieHeader(): String =
    response.getHeader(HttpHeaders.SET_COOKIE) ?: error("no Set-Cookie header on response")

/** The session cookie a login or logout response set, ready to send on the next request. */
fun MvcResult.sessionCookie(): Cookie {
    val token = setCookieHeader().substringAfter("$SESSION_COOKIE=").substringBefore(';')
    return Cookie(SESSION_COOKIE, token)
}

/** Logs in as the configured Owner and returns the session cookie. */
fun MockMvc.ownerSession(): Cookie = loginAs().andExpect(status().isOk).andReturn().sessionCookie()
