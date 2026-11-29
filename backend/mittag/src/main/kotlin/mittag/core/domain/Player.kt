package mittag.core.domain

import java.time.Instant

/**
 * A person who plays, with a name unique across all Circles (glossary: Player). Takes part in any number of
 * Circles through Circle Memberships. The [name] is stored normalized by [normalizePlayerName].
 */
data class Player(
    val id: PlayerId,
    val name: String,
    val createdAt: Instant,
)

/** A typed id keeps domain signatures explicit and avoids passing bare strings around. */
@JvmInline
value class PlayerId(val value: String)

/**
 * Trims the name and collapses every run of whitespace into one space; the case is kept. Whitespace is
 * ASCII whitespace or any Unicode space separator (non-breaking spaces included), as the frontend's `\s`
 * matches. Every Player name goes through this one function before it is checked or stored.
 */
fun normalizePlayerName(raw: String): String = raw.trim().replace(WHITESPACE_RUN, " ")

private val WHITESPACE_RUN = Regex("[\\s\\p{Z}]+")

/**
 * The key a name is unique by: the normalized name, lower-cased. Names that differ only in case or spacing
 * have the same key, so they are the same Player (glossary: Player).
 */
fun playerNameKey(name: String): String = normalizePlayerName(name).lowercase()
