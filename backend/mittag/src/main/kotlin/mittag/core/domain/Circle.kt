package mittag.core.domain

import java.time.Instant

/**
 * A group of people who play together and share one history (glossary: Circle). The name is for
 * people to read and is not unique; the [slug] tells Circles apart and never changes after creation,
 * because the Shared Login cookie path is built from it (ADR 0004). The Shared Login password is held
 * only as an opaque bcrypt hash.
 */
data class Circle(
    val id: CircleId,
    val slug: String,
    val name: String,
    val sharedLoginPasswordHash: String,
    val createdAt: Instant,
)

/** A typed id keeps domain signatures explicit and avoids passing bare strings around. */
@JvmInline
value class CircleId(val value: String)

/**
 * What an Account may do in a Circle, as shown to it. [OWNER] reaches every Circle without being a
 * Circle Admin there, and an Owner who is also a Circle Admin is shown as [OWNER]. [CIRCLE_ADMIN]
 * manages one Circle through its Circle Admin row. [SHARED_LOGIN] is the access of a session that
 * unlocked the Circle with its Shared Login; no use case returns it yet, and #210 starts doing so.
 */
enum class CircleAccess {
    OWNER,
    CIRCLE_ADMIN,
    SHARED_LOGIN,
}
