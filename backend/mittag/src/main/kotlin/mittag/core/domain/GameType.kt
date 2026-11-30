package mittag.core.domain

/**
 * A Game Type a Play can be of, identified by its [key] (glossary: Game Type). Each game contributes its
 * GameType beans from its own configuration; core collects them and names none. A data class, not a value
 * class, so Spring can inject the `List<GameType>` of the beans.
 */
data class GameType(val key: String)
