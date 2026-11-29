package mittag.tichu.vocabulary

import mittag.core.vocabulary.ErrorCode
import mittag.core.vocabulary.FieldAnchoredApiException

/**
 * Thrown when a recorded Tichu Game breaks a Tichu rule that tichu-core checks, with the field the frontend anchors
 * the problem to (`baseScore`, `position` or `bombs`). Mapped to HTTP 400 through the core's [ErrorCode.GAME_INVALID].
 */
class GameInvalidException(
    field: String,
    message: String,
) : FieldAnchoredApiException(ErrorCode.GAME_INVALID, field, message)
