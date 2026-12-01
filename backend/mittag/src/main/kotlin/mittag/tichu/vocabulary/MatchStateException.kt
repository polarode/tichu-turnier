package mittag.tichu.vocabulary

import mittag.core.vocabulary.ApiException
import mittag.core.vocabulary.ErrorCode

/**
 * Thrown when a Tichu Match is not in a state that allows the operation: a Game recorded into a finished Match, or
 * Abandon, Draw or Reopen on the wrong state. Not anchored to a field. Mapped to HTTP 409 through the core's
 * [ErrorCode.MATCH_STATE].
 */
class MatchStateException(message: String) : ApiException(ErrorCode.MATCH_STATE, message)
