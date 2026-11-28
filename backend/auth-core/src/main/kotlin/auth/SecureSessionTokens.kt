package auth

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Session token generation and storage hashing. Tokens are 256 bits from [SecureRandom],
 * encoded URL-safe for cookie/header transport; only their SHA-256 digest is meant to be
 * persisted. A fast digest is sufficient here — unlike passwords, the token has full
 * entropy, so there is nothing to brute-force.
 *
 * A plain class: the app wires it in its own configuration.
 */
class SecureSessionTokens(
    private val secureRandom: SecureRandom = SecureRandom(),
) {

    /** A new random token: 43 base64url characters without padding. */
    fun generate(): String {
        val bytes = ByteArray(TOKEN_BYTES)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /** Lowercase hex SHA-256 of the token's UTF-8 bytes. */
    fun hash(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(token.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TOKEN_BYTES = 32
    }
}
