package mittag.core.infra.security

/**
 * The authority granted to an account session. The chain decides by authority, so a future
 * session kind gets its own authority and cannot pass an account endpoint by accident.
 */
const val ACCOUNT_SESSION_AUTHORITY = "ROLE_ACCOUNT_SESSION"

/**
 * The authority granted to a Shared Login session. Two kinds of route accept it: the Circle read, which is open
 * to the chain and whose use case decides access, and the Players of a Circle (GET and POST
 * under `/api/circles/{slug}/players`, and the Tichu Games under `/api/circles/{slug}/tichu/games`), which the chain
 * lets through to a use case that checks the Circle. Every other route needs [ACCOUNT_SESSION_AUTHORITY], so a
 * Shared Login can never pass an account endpoint such as rename or the Shared Login password.
 */
const val CIRCLE_SESSION_AUTHORITY = "ROLE_CIRCLE_SESSION"
