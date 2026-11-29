package auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BcryptHashTest {

    @Test
    fun `a well-formed bcrypt hash is accepted`() {
        assertTrue(isBcryptHash(VALID_HASH))
    }

    @Test
    fun `a truncated hash is rejected`() {
        assertFalse(isBcryptHash("\$2a\$12"))
    }

    @Test
    fun `a hash whose dollar signs were doubled by a deployment tool is rejected`() {
        assertFalse(isBcryptHash("\$\$" + VALID_HASH.removePrefix("\$")))
    }

    private companion object {
        // A 60-character bcrypt hash (cost 10) of a known password, as produced by htpasswd or
        // Spring Security BCryptPasswordEncoder.
        const val VALID_HASH = "\$2a\$10\$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy"
    }
}
