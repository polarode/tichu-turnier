package auth

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FailedAttemptLimiterTest {

    private val clock = MutableClock(Instant.parse("2026-01-01T10:00:00Z"))
    private val limiter = FailedAttemptLimiter(clock, maxFailures = 5, window = Duration.ofMinutes(15))

    @Test
    fun `source is not blocked after four failures`() {
        repeat(4) { limiter.registerFailure(IP) }

        assertFalse(limiter.isBlocked(IP))
    }

    @Test
    fun `source is blocked after five failures`() {
        repeat(5) { limiter.registerFailure(IP) }

        assertTrue(limiter.isBlocked(IP))
    }

    @Test
    fun `source is unblocked once the window has passed`() {
        repeat(5) { limiter.registerFailure(IP) }

        clock.current = clock.current.plus(Duration.ofMinutes(15)).plusMillis(1)

        assertFalse(limiter.isBlocked(IP))
    }

    @Test
    fun `source is still blocked exactly at the window boundary`() {
        repeat(5) { limiter.registerFailure(IP) }

        clock.current = clock.current.plus(Duration.ofMinutes(15))

        assertTrue(limiter.isBlocked(IP))
    }

    @Test
    fun `success clears the failure history of the source`() {
        repeat(5) { limiter.registerFailure(IP) }

        limiter.registerSuccess(IP)

        assertFalse(limiter.isBlocked(IP))
    }

    @Test
    fun `failures of one source do not block another source`() {
        repeat(5) { limiter.registerFailure(IP) }

        assertFalse(limiter.isBlocked(OTHER_IP))
    }

    private class MutableClock(var current: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = current
    }

    private companion object {
        const val IP = "203.0.113.7"
        const val OTHER_IP = "198.51.100.9"
    }
}
