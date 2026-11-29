package mittag.core.infra.security

/**
 * The authority granted to an account session. The chain decides by authority, so a future
 * session kind gets its own authority and cannot pass an account endpoint by accident.
 */
const val ACCOUNT_SESSION_AUTHORITY = "ROLE_ACCOUNT_SESSION"

/**
 * The authority granted to a Shared Login session. No route requires it: the Circle read is open to the chain
 * and its use case decides access, so a Shared Login reaches only its own Circle. Every other route needs
 * [ACCOUNT_SESSION_AUTHORITY], so a Shared Login can never pass an account endpoint.
 */
const val CIRCLE_SESSION_AUTHORITY = "ROLE_CIRCLE_SESSION"
