package auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BcryptPasswordHasherTest {

    private val hasher = BcryptPasswordHasher()

    @Test
    fun `hashed password matches the original password`() {
        val hash = hasher.hash("correct horse")

        assertTrue(hasher.matches("correct horse", hash))
    }

    @Test
    fun `hashed password does not match a different password`() {
        val hash = hasher.hash("correct horse")

        assertFalse(hasher.matches("wrong horse", hash))
    }

    @Test
    fun `hash is a bcrypt hash`() {
        assertTrue(hasher.hash("correct horse").startsWith("\$2"))
    }
}
