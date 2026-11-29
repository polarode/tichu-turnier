package mittag.core.domain

import java.time.Instant

/**
 * A Shared Login session of one [Circle] (glossary: Shared Login). Only the digest of the opaque token
 * is stored; the raw token lives in the Circle's httpOnly cookie, which travels only to that Circle's
 * API (mittag ADR 0004). [renewedAt] records when the expiry was last set: the login, then each sliding
 * renewal.
 */
data class CircleSession(
    val tokenHash: String,
    val circleId: CircleId,
    val createdAt: Instant,
    val renewedAt: Instant,
    val expiresAt: Instant,
) {
    fun isExpired(now: Instant): Boolean = !expiresAt.isAfter(now)
}

/** The Shared Login actor of one [Circle]: a session that unlocked that Circle and no other. */
data class SharedLoginActor(val circleId: CircleId) : Actor

/** Outbound port: persistence for [CircleSession]. Implemented in `infra/persistence`. */
interface CircleSessionRepository {

    fun save(session: CircleSession): CircleSession

    fun findByTokenHash(tokenHash: String): CircleSession?

    fun deleteByTokenHash(tokenHash: String)

    /**
     * Slides an existing session to new times. Only updates a row that is still there and reports whether it
     * was, so a session revoked meanwhile (a password rotation) is never written back.
     */
    fun renew(tokenHash: String, renewedAt: Instant, expiresAt: Instant): Boolean

    /** Deletes every Shared Login session of one Circle; part of a password rotation. */
    fun deleteByCircle(circleId: CircleId)

    /** Bulk-deletes every session whose expiry has passed; part of the periodic sweep. */
    fun deleteExpiredBefore(now: Instant)
}
