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

/**
 * The shape of a Circle slug: 3 to 40 characters of a-z, 0-9 and hyphen. It is the only text that becomes part
 * of a Shared Login cookie path, so every place that takes a slug from a request checks it against this.
 */
val CIRCLE_SLUG_PATTERN = Regex("[a-z0-9-]{3,40}")

/** A typed id keeps domain signatures explicit and avoids passing bare strings around. */
@JvmInline
value class CircleId(val value: String)

/**
 * What an Account may do in a Circle, as shown to it. [OWNER] reaches every Circle without being a
 * Circle Admin there, and an Owner who is also a Circle Admin is shown as [OWNER]. [CIRCLE_ADMIN]
 * manages one Circle through its Circle Admin row. [SHARED_LOGIN] is the access of a session that
 * unlocked the Circle with its Shared Login, and the Shared Login login is the one that returns it.
 */
enum class CircleAccess {
    OWNER,
    CIRCLE_ADMIN,
    SHARED_LOGIN,
}
