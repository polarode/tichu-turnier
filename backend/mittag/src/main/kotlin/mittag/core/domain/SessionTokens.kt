package mittag.core.domain

/**
 * Outbound port for opaque session tokens. [generate] returns a value with enough entropy to
 * resist guessing; [hash] is a stable, one-way digest so only the digest is persisted and
 * lookups stay deterministic.
 */
interface SessionTokens {

    fun generate(): String

    fun hash(token: String): String
}
