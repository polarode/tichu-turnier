package mittag.tichu.application.usecase

import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * The current time as the Tichu commands store it. Postgres stores microseconds, so the time is truncated to them here:
 * the times an answer carries then equal the stored ones.
 */
internal fun Clock.storedNow(): Instant = instant().truncatedTo(ChronoUnit.MICROS)
