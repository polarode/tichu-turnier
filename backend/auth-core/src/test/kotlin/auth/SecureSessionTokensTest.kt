package auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SecureSessionTokensTest {

    private val tokens = SecureSessionTokens()

    @Test
    fun `generated token is 43 base64url characters without padding`() {
        val token = tokens.generate()

        assertEquals(43, token.length)
        assertTrue(token.matches(Regex("[A-Za-z0-9_-]{43}")), "unexpected token format: $token")
    }

    @Test
    fun `each generated token is different`() {
        assertNotEquals(tokens.generate(), tokens.generate())
    }

    @Test
    fun `hash is the lowercase hex SHA-256 digest of the token`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            tokens.hash("abc"),
        )
    }
}
