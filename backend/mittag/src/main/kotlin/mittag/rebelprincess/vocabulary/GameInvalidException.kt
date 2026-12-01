package mittag.rebelprincess.vocabulary

import mittag.core.vocabulary.ErrorCode
import mittag.core.vocabulary.FieldAnchoredApiException

/**
 * Thrown when a recorded Rebel Princess Round breaks a rule that rebelprincess checks (glossary: Round Card), with the
 * field the frontend anchors the problem to: `proposals` for the sum, `seats` for the player count. Mapped to HTTP 400
 * through the core's [ErrorCode.GAME_INVALID].
 */
class GameInvalidException(
    field: String,
    message: String,
) : FieldAnchoredApiException(ErrorCode.GAME_INVALID, field, message)
