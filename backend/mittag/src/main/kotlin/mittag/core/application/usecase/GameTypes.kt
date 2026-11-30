package mittag.core.application.usecase

import mittag.core.domain.GameType
import mittag.core.vocabulary.InvalidFieldException

/**
 * The registered Game Types, collected from the beans each game contributes. Resolves the raw `gameType` of a request
 * to its registered [GameType]; anything missing, blank or unregistered is refused on the field `gameType`.
 */
class GameTypes(registered: List<GameType>) {

    private val byKey: Map<String, GameType> = registered.associateBy { it.key }

    fun resolve(raw: String?): GameType {
        if (raw.isNullOrBlank()) {
            throw InvalidFieldException("gameType", "A game type is required")
        }
        return byKey[raw] ?: throw InvalidFieldException("gameType", "Unknown game type '$raw'")
    }
}
