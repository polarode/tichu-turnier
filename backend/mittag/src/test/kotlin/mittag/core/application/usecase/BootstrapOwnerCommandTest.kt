package mittag.core.application.usecase

import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.AccountRepository
import mittag.core.domain.AccountRole
import mittag.core.domain.IdGenerator
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pure unit test: no Spring context, no database. Covers the Owner bootstrap's rules:
 * create the configured Owner with a normalized email, converge an existing Owner's
 * credential, leave earlier Owners alone, refuse a malformed hash before touching the
 * repository, and no-op when unconfigured.
 */
class BootstrapOwnerCommandTest {

    private val now = Instant.parse("2026-01-01T12:00:00Z")
    private val fixedClock = Clock.fixed(now, ZoneOffset.UTC)
    private val accounts = InMemoryAccountRepository()

    private val idGenerator = object : IdGenerator {
        private var counter = 0
        override fun newId(): String = "owner-${++counter}"
    }

    private fun bootstrap(
        email: String = "owner@example.com",
        hash: String = OWNER_HASH,
        repository: AccountRepository = accounts,
    ) = BootstrapOwnerCommand(repository, idGenerator, fixedClock, email, hash)

    private fun storedOwner(id: String, email: String, passwordHash: String) = accounts.save(
        Account(
            id = AccountId(id),
            email = email,
            passwordHash = passwordHash,
            role = AccountRole.OWNER,
            createdAt = now,
        ),
    )

    @Test
    fun `creates the owner from configuration with a normalized email`() {
        val owner = bootstrap(email = "  Owner@Example.com ").ensureOwner()!!

        assertEquals("owner@example.com", owner.email)
        assertEquals(AccountRole.OWNER, owner.role)
        assertEquals(OWNER_HASH, owner.passwordHash, "the configured hash is stored verbatim")
        assertEquals(now, owner.createdAt)
        assertEquals(1, accounts.size())
    }

    @Test
    fun `a blank email skips the bootstrap without saving anything`() {
        assertNull(bootstrap(email = "   ").ensureOwner())

        assertEquals(0, accounts.size())
    }

    @Test
    fun `a blank hash skips the bootstrap without saving anything`() {
        assertNull(bootstrap(hash = "   ").ensureOwner())

        assertEquals(0, accounts.size())
    }

    @Test
    fun `refuses a truncated hash on an empty repository without creating an owner`() {
        assertFailsWith<IllegalStateException> {
            bootstrap(hash = TRUNCATED_HASH).ensureOwner()
        }

        assertEquals(0, accounts.size(), "no owner may be created from a malformed hash")
    }

    @Test
    fun `refuses a dollar-escaped hash before any repository call`() {
        assertFailsWith<IllegalStateException> {
            bootstrap(hash = DOUBLE_ESCAPED_HASH, repository = UntouchableAccountRepository).ensureOwner()
        }
    }

    @Test
    fun `refusal names the setting but never echoes the configured value`() {
        val error = assertFailsWith<IllegalStateException> {
            bootstrap(hash = TRUNCATED_HASH).ensureOwner()
        }

        val message = error.message.orEmpty()
        assertTrue(message.contains("OWNER_PASSWORD_HASH"), "message should name the env variable: $message")
        assertTrue(message.contains("app.auth.owner.password-hash"), "message should name the property: $message")
        assertTrue(message.contains("bcrypt"), "message should say it must be a bcrypt hash: $message")
        assertTrue(!message.contains(TRUNCATED_HASH), "message must never contain the configured value: $message")
    }

    @Test
    fun `converges an existing owner's credential from configuration`() {
        val existing = storedOwner(id = "owner", email = "owner@example.com", passwordHash = OWNER_HASH)

        val owner = bootstrap(email = "Owner@Example.com", hash = ROTATED_HASH).ensureOwner()!!

        assertEquals(existing.id, owner.id)
        assertEquals(ROTATED_HASH, owner.passwordHash, "rotating the configured hash updates the owner")
        assertEquals(1, accounts.size())
    }

    @Test
    fun `a malformed hash never overwrites a working owner credential`() {
        storedOwner(id = "owner", email = "owner@example.com", passwordHash = OWNER_HASH)

        assertFailsWith<IllegalStateException> {
            bootstrap(hash = TRUNCATED_HASH).ensureOwner()
        }

        assertEquals(OWNER_HASH, accounts.findByEmail("owner@example.com")!!.passwordHash)
    }

    @Test
    fun `an unchanged configuration saves nothing`() {
        storedOwner(id = "owner", email = "owner@example.com", passwordHash = OWNER_HASH)
        val savesBefore = accounts.saveCount

        val owner = bootstrap().ensureOwner()!!

        assertEquals("owner", owner.id.value)
        assertEquals(savesBefore, accounts.saveCount, "a re-run with the same configuration must not write")
    }

    @Test
    fun `a new configured email adds a second owner and leaves the first untouched`() {
        storedOwner(id = "first", email = "first@example.com", passwordHash = OWNER_HASH)

        val second = bootstrap(email = "second@example.com", hash = ROTATED_HASH).ensureOwner()!!

        assertEquals("second@example.com", second.email)
        assertEquals(2, accounts.size())
        val first = accounts.findByEmail("first@example.com")!!
        assertEquals(AccountId("first"), first.id)
        assertEquals(OWNER_HASH, first.passwordHash, "an earlier owner keeps its credential")
        assertEquals(AccountRole.OWNER, first.role, "an earlier owner stays an owner")
    }

    private companion object {
        /** A well-formed bcrypt hash: `$2a$` + two-digit cost + 53 characters (60 in total). */
        val OWNER_HASH = "\$2a\$10\$" + "a".repeat(53)
        val ROTATED_HASH = "\$2b\$12\$" + "B".repeat(53)

        /** What a deployment tool leaves behind when it interpolates the `$` characters of a real hash. */
        const val TRUNCATED_HASH = "\$2a\$12"

        /** The `$`-escaped form (`$$`) some deployment tools expect, left unresolved. */
        val DOUBLE_ESCAPED_HASH = "\$\$2a\$\$10\$\$" + "a".repeat(53)
    }
}

/** In-memory double for [AccountRepository]: counts saves so a test can see whether a write happened. */
private class InMemoryAccountRepository : AccountRepository {

    private val accounts = LinkedHashMap<String, Account>()
    var saveCount = 0
        private set

    fun size(): Int = accounts.size

    override fun save(account: Account): Account {
        saveCount++
        accounts[account.id.value] = account
        return account
    }

    override fun findById(id: AccountId): Account? = accounts[id.value]

    override fun findByEmail(email: String): Account? =
        accounts.values.firstOrNull { it.email == email }
}

/** Fails the test if the use case reaches the repository at all. */
private object UntouchableAccountRepository : AccountRepository {
    override fun save(account: Account): Account = throw AssertionError("repository must not be written")

    override fun findById(id: AccountId): Account? = throw AssertionError("repository must not be read")

    override fun findByEmail(email: String): Account? = throw AssertionError("repository must not be read")
}
