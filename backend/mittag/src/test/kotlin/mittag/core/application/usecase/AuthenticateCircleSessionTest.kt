package mittag.core.application.usecase

import mittag.core.domain.SharedLoginActor
import org.junit.jupiter.api.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pure unit tests for resolving a Shared Login token to its Circle over in-memory fakes. Each test names one
 * rule of the sliding Circle session (mittag ADR 0004, issue #210).
 */
class AuthenticateCircleSessionTest {

    private val fixture = CircleFixture()

    @Test
    fun `a valid token authenticates the shared login of the circle that issued it, not renewed`() {
        val circle = fixture.create(slug = "lunch-crew", password = "correct horse")
        val issued = fixture.loginToCircle("lunch-crew", "correct horse")

        val authenticated = assertNotNull(fixture.authenticateCircleSession(issued.token))

        assertEquals(SharedLoginActor(circle.id), authenticated.actor)
        assertFalse(authenticated.renewed)
    }

    @Test
    fun `a session last renewed more than 24 hours ago is renewed to 180 days from now`() {
        val circle = fixture.create(slug = "lunch-crew", password = "correct horse")
        fixture.saveCircleSession(
            rawToken = "stale-token",
            circleId = circle.id,
            renewedAt = FIXED_NOW.minus(Duration.ofHours(25)),
            expiresAt = FIXED_NOW.plus(Duration.ofDays(100)),
        )

        val authenticated = assertNotNull(fixture.authenticateCircleSession("stale-token"))

        assertTrue(authenticated.renewed)
        assertEquals(SharedLoginActor(circle.id), authenticated.actor)
        assertEquals(FIXED_NOW.plus(Duration.ofDays(180)), fixture.storedSession("stale-token")!!.expiresAt)
    }

    @Test
    fun `an expired session authenticates nobody`() {
        val circle = fixture.create(slug = "lunch-crew", password = "correct horse")
        fixture.saveCircleSession(
            rawToken = "expired-token",
            circleId = circle.id,
            renewedAt = FIXED_NOW.minus(Duration.ofDays(181)),
            expiresAt = FIXED_NOW.minusSeconds(1),
        )

        assertNull(fixture.authenticateCircleSession("expired-token"))
    }

    @Test
    fun `an unknown token authenticates nobody`() {
        fixture.create(slug = "lunch-crew", password = "correct horse")

        assertNull(fixture.authenticateCircleSession("never-issued-token"))
    }
}
