package mittag.core.application.usecase

import mittag.core.domain.CircleAccess
import mittag.core.vocabulary.InvalidCredentialsException
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.TooManyAttemptsException
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertNotNull

/**
 * Pure unit tests for the Shared Login use cases over in-memory fakes: no Spring context, no database.
 * Each test names one rule of the Shared Login spec (mittag ADR 0004, issue #210).
 */
class CircleLoginUseCasesTest {

    private val fixture = CircleFixture()

    @Test
    fun `the right password issues a session for that circle that lasts 180 days`() {
        val circle = fixture.create(slug = "lunch-crew", password = "correct horse")

        val issued = fixture.loginToCircle("lunch-crew", "correct horse")

        assertEquals(CircleAccess.SHARED_LOGIN, issued.view.access)
        assertEquals(circle, issued.view.circle)
        val stored = assertNotNull(fixture.storedSession(issued.token))
        assertEquals(circle.id, stored.circleId)
        assertEquals(Instant.parse("2026-01-01T12:00:00Z"), stored.createdAt)
        assertEquals(Instant.parse("2026-06-30T12:00:00Z"), stored.expiresAt)
    }

    @Test
    fun `a wrong password is refused as invalid credentials and issues no session`() {
        fixture.create(slug = "lunch-crew", password = "correct horse")

        assertFailsWith<InvalidCredentialsException> { fixture.loginToCircle("lunch-crew", "wrong password") }

        assertEquals(0, fixture.circleSessions.size)
    }

    @Test
    fun `after twenty wrong passwords the right password is refused as too many attempts`() {
        fixture.create(slug = "lunch-crew", password = "correct horse")
        repeat(20) {
            assertFailsWith<InvalidCredentialsException> { fixture.loginToCircle("lunch-crew", "wrong password") }
        }

        assertFailsWith<TooManyAttemptsException> { fixture.loginToCircle("lunch-crew", "correct horse") }
    }

    @Test
    fun `a successful login does not reset the failure count, so one known password cannot unlock guessing another`() {
        fixture.create(slug = "lunch-crew", password = "correct horse")
        fixture.create(slug = "other-crew", password = "battery staple")
        repeat(19) {
            assertFailsWith<InvalidCredentialsException> { fixture.loginToCircle("other-crew", "guess") }
        }
        fixture.loginToCircle("lunch-crew", "correct horse")
        assertFailsWith<InvalidCredentialsException> { fixture.loginToCircle("other-crew", "guess") }

        assertFailsWith<TooManyAttemptsException> { fixture.loginToCircle("other-crew", "battery staple") }
    }

    @Test
    fun `an unknown slug is refused as not found`() {
        assertFailsWith<NotFoundException> { fixture.loginToCircle("no-such-crew", "correct horse") }
    }

    @Test
    fun `a successful login ends the previous session of the same browser`() {
        fixture.create(slug = "lunch-crew", password = "correct horse")
        val first = fixture.loginToCircle("lunch-crew", "correct horse")

        val second = fixture.loginToCircle("lunch-crew", "correct horse", previousToken = first.token)

        assertNull(fixture.storedSession(first.token))
        assertNotNull(fixture.storedSession(second.token))
    }

    @Test
    fun `logout deletes the session of the token`() {
        fixture.create(slug = "lunch-crew", password = "correct horse")
        val issued = fixture.loginToCircle("lunch-crew", "correct horse")

        fixture.logoutFromCircle(issued.token)

        assertNull(fixture.storedSession(issued.token))
    }

    @Test
    fun `logout with a token that has no session is a no-op`() {
        fixture.create(slug = "lunch-crew", password = "correct horse")

        fixture.logoutFromCircle("never-issued-token")

        assertEquals(0, fixture.circleSessions.size)
    }
}
