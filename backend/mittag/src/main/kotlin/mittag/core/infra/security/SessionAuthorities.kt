package mittag.core.infra.security

/**
 * The authority granted to an account session. The chain decides by authority, so a future
 * session kind gets its own authority and cannot pass an account endpoint by accident.
 */
const val ACCOUNT_SESSION_AUTHORITY = "ROLE_ACCOUNT_SESSION"
