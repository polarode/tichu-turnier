package turnier.application.usecase

import auth.FailedAttemptLimiter
import turnier.application.api.LoginAdmin
import turnier.application.api.RegisterAdmin
import turnier.testsupport.MutableClock
import turnier.domain.AdminRole
import turnier.domain.AdminSession
import turnier.domain.AdminStatus
import turnier.domain.IdGenerator
import turnier.domain.SessionId
import turnier.domain.SessionTokens
import turnier.infra.security.BcryptPasswordHasherAdapter
import turnier.testsupport.InMemoryAdminInviteRepository
import turnier.testsupport.InMemoryAdminSessionRepository
import turnier.testsupport.InMemoryAdminUserRepository
import turnier.vocabulary.EmailAlreadyRegisteredException
import turnier.vocabulary.AccountDisabledException
import turnier.vocabulary.AccountPendingException
import turnier.vocabulary.InvalidCredentialsException
import turnier.vocabulary.TooManyAttemptsException
import turnier.vocabulary.UnauthenticatedException
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Pure unit test: no Spring context. Ports are satisfied with in-memory repositories
 * and small fakes; the password hasher is the real bcrypt adapter so the "never store
 * plaintext" rule is exercised against real hashing.
 */
class AdminAuthUseCasesTest {

    private val now = Instant.parse("2026-01-01T12:00:00Z")
    private val fixedClock = Clock.fixed(now, ZoneOffset.UTC)
    private val ttl = Duration.ofDays(7)

    private val users = InMemoryAdminUserRepository()
    private val invites = InMemoryAdminInviteRepository()
    private val sessions = InMemoryAdminSessionRepository()
    private val passwordHasher = BcryptPasswordHasherAdapter()
    private val sessionTokens = object : SessionTokens {
        private var counter = 0
        override fun generate(): String = "token-${++counter}"
        override fun hash(token: String): String = "hash:$token"
    }
    private val idGenerator = object : IdGenerator {
        private var counter = 0
        override fun newId(): String = "id-${++counter}"
    }

    private val sessionIssuer = AdminSessionIssuer(sessions, sessionTokens, idGenerator, ttl)
    private val registerAdmin = RegisterAdminCommand(users, invites, passwordHasher, sessionTokens, idGenerator, fixedClock)
    private val loginClock = MutableClock(now)
    private val loginAdmin = LoginAdminCommand(
        users, passwordHasher, sessionIssuer,
        FailedAttemptLimiter(loginClock, maxFailures = 5, window = Duration.ofMinutes(15)), loginClock,
    )
    private val refreshSession = RefreshSessionCommand(sessions, users, sessionTokens, sessionIssuer, fixedClock)
    private val logoutAdmin = LogoutAdminCommand(sessions, sessionTokens)

    /**
     * Registers an account and promotes it to ACTIVE. Registration alone now yields a
     * PENDING account (Phase 4) that cannot log in, so tests of the session flow start
     * from an approved account.
     */
    private fun registerActive(email: String, password: String = "s3cret-pw") =
        users.save(
            registerAdmin.register(RegisterAdmin.RegisterAdminRequest(email, password))
                .copy(status = AdminStatus.ACTIVE),
        )

    @Test
    fun `register stores the account with a hashed password and normalized email`() {
        val user = registerAdmin.register(RegisterAdmin.RegisterAdminRequest("  Ada@Example.com ", "s3cret-pw"))

        assertEquals("ada@example.com", user.email, "email is trimmed and lowercased")
        assertNotEquals("s3cret-pw", user.passwordHash, "the raw password is never stored")
        assertTrue(passwordHasher.matches("s3cret-pw", user.passwordHash), "the stored hash verifies the password")
        assertEquals(now, user.createdAt)
        assertEquals(AdminStatus.PENDING, user.status, "a new registration awaits approval")
        assertEquals(AdminRole.ADMIN, user.role, "registration never mints an owner")
    }

    @Test
    fun `register rejects a duplicate email regardless of case`() {
        registerAdmin.register(RegisterAdmin.RegisterAdminRequest("ada@example.com", "s3cret-pw"))

        assertFailsWith<EmailAlreadyRegisteredException> {
            registerAdmin.register(RegisterAdmin.RegisterAdminRequest("ADA@Example.com", "other-pw"))
        }
    }

    @Test
    fun `login issues a session whose raw token is never stored`() {
        registerActive("ada@example.com")

        val issued = loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw"))

        assertTrue(issued.token.isNotBlank())
        assertEquals(now.plus(ttl), issued.expiresAt)
        assertEquals("ada@example.com", issued.email)
        val stored = sessions.findByTokenHash(sessionTokens.hash(issued.token))
        assertTrue(stored != null, "the session is persisted under its token hash")
        assertNotEquals(issued.token, stored!!.tokenHash, "only the hash is stored, not the raw token")
    }

    @Test
    fun `login with an unknown email fails as invalid credentials`() {
        assertFailsWith<InvalidCredentialsException> {
            loginAdmin.login(LoginAdmin.LoginAdminRequest("nobody@example.com", "whatever"))
        }
    }

    @Test
    fun `login with a wrong password fails as invalid credentials`() {
        registerActive("ada@example.com")

        assertFailsWith<InvalidCredentialsException> {
            loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "wrong-pw"))
        }
    }

    @Test
    fun `login on a pending account is refused with a pending code`() {
        registerAdmin.register(RegisterAdmin.RegisterAdminRequest("ada@example.com", "s3cret-pw"))

        assertFailsWith<AccountPendingException> {
            loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw"))
        }
    }

    @Test
    fun `login on a disabled account is refused with a disabled code`() {
        val user = registerActive("ada@example.com")
        users.save(user.copy(status = AdminStatus.DISABLED))

        assertFailsWith<AccountDisabledException> {
            loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw"))
        }
    }

    @Test
    fun `login with a wrong password on a pending account stays invalid credentials`() {
        registerAdmin.register(RegisterAdmin.RegisterAdminRequest("ada@example.com", "s3cret-pw"))

        assertFailsWith<InvalidCredentialsException> {
            loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "wrong-pw"))
        }
    }

    // ------------------------------------------------------------- rate limiting

    @Test
    fun `five failed logins block that ip - even the correct password is refused until the window passes`() {
        registerActive("ada@example.com")
        val attackerIp = "203.0.113.7"

        repeat(5) {
            assertFailsWith<InvalidCredentialsException> {
                loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "wrong-pw", attackerIp))
            }
        }

        // Blocked: the correct password is not even checked for this ip.
        assertFailsWith<TooManyAttemptsException> {
            loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw", attackerIp))
        }

        // Per-ip: a request without an ip is never limited, and another ip is unaffected.
        assertTrue(loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw", "198.51.100.9")).token.isNotBlank())
        assertTrue(loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw", null)).token.isNotBlank())

        // Once the window has passed, the blocked ip can log in again.
        loginClock.advance(Duration.ofMinutes(16))
        assertTrue(loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw", attackerIp)).token.isNotBlank())
    }

    @Test
    fun `a successful login clears the ip's failures and a correct password on a pending account is not counted`() {
        registerAdmin.register(RegisterAdmin.RegisterAdminRequest("ada@example.com", "s3cret-pw"))
        val ip = "203.0.113.7"

        // Correct password on a pending account: refused, but not a failure for the limiter.
        repeat(5) {
            assertFailsWith<AccountPendingException> {
                loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw", ip))
            }
        }
        users.save(users.findByEmail("ada@example.com")!!.copy(status = AdminStatus.ACTIVE))

        // Four failures, then a success, clears the history: four more failures still do not block.
        repeat(4) {
            assertFailsWith<InvalidCredentialsException> {
                loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "wrong-pw", ip))
            }
        }
        assertTrue(loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw", ip)).token.isNotBlank())
        repeat(4) {
            assertFailsWith<InvalidCredentialsException> {
                loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "wrong-pw", ip))
            }
        }
        assertTrue(loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw", ip)).token.isNotBlank())
    }

    @Test
    fun `refresh rotates the token and invalidates the old one`() {
        registerActive("ada@example.com")
        val first = loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw"))

        val second = refreshSession.refresh(first.token)

        assertNotEquals(first.token, second.token, "refresh issues a new token")
        assertFailsWith<UnauthenticatedException> { refreshSession.refresh(first.token) }
        // the rotated token still works
        assertEquals(second.email, refreshSession.refresh(second.token).email)
    }

    @Test
    fun `refresh rejects an expired session`() {
        registerActive("ada@example.com")
        val user = users.findByEmail("ada@example.com")!!
        val rawToken = "expired-token"
        sessions.save(
            AdminSession(
                id = SessionId("expired-session"),
                adminUserId = user.id,
                tokenHash = sessionTokens.hash(rawToken),
                createdAt = now.minus(Duration.ofDays(8)),
                expiresAt = now.minus(Duration.ofDays(1)),
            ),
        )

        assertFailsWith<UnauthenticatedException> { refreshSession.refresh(rawToken) }
    }

    @Test
    fun `refresh rejects an unknown session`() {
        assertFailsWith<UnauthenticatedException> { refreshSession.refresh("never-issued") }
    }

    @Test
    fun `logout invalidates the session`() {
        registerActive("ada@example.com")
        val issued = loginAdmin.login(LoginAdmin.LoginAdminRequest("ada@example.com", "s3cret-pw"))

        logoutAdmin.logout(issued.token)

        assertFailsWith<UnauthenticatedException> { refreshSession.refresh(issued.token) }
    }

    @Test
    fun `logout is idempotent for an unknown token`() {
        logoutAdmin.logout("never-issued")
    }
}
