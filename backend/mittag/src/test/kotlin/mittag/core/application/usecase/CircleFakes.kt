package mittag.core.application.usecase

import mittag.core.application.api.AuthenticatedCircleSession
import mittag.core.application.api.CircleView
import mittag.core.application.api.CreateCircle
import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.Actor
import mittag.core.domain.AccountRole
import mittag.core.domain.Circle
import auth.FailedAttemptLimiter
import mittag.core.application.api.IssuedCircleSession
import mittag.core.application.api.LoginToCircle
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleId
import mittag.core.domain.CircleMembership
import mittag.core.domain.CircleMembershipRepository
import mittag.core.domain.CircleRepository
import mittag.core.domain.CircleSession
import mittag.core.domain.GameType
import mittag.core.domain.CircleSessionRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.PasswordHasher
import mittag.core.domain.Play
import mittag.core.domain.PlayId
import mittag.core.domain.PlayRepository
import mittag.core.domain.PlayerId
import mittag.core.domain.Player
import mittag.core.domain.PlayerRepository
import mittag.core.domain.playerNameKey
import mittag.core.domain.SessionTokens
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** The instant every circle in these tests is created at. */
internal val FIXED_NOW: Instant = Instant.parse("2026-01-01T12:00:00Z")

/**
 * Wires the Circle use cases over in-memory fakes of their ports. Each test builds one fixture,
 * so the repositories start empty and the Owner is the only Account that exists.
 */
internal class CircleFixture {

    val circles = InMemoryCircleRepository()
    val admins = InMemoryCircleAdminRepository()
    val owner = Account(
        id = AccountId("owner-account"),
        email = "owner@example.com",
        passwordHash = "owner-hash",
        role = AccountRole.OWNER,
        createdAt = FIXED_NOW,
    )

    private val idGenerator = SequentialIdGenerator()
    private val playerIdGenerator = SequentialIdGenerator("player")
    val memberships = InMemoryCircleMembershipRepository()
    val players = InMemoryPlayerRepository(memberships)
    private val clock: Clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC)

    val circleSessions = InMemoryCircleSessionRepository()
    val sessionTokens = SequentialSessionTokens()
    private val circleLoginLimiter = FailedAttemptLimiter(clock, 20, Duration.ofMinutes(15))

    /** Saves a Shared Login session under [rawToken] with the given renewal and expiry, to set up a stale or expired one. */
    fun saveCircleSession(rawToken: String, circleId: CircleId, renewedAt: Instant, expiresAt: Instant) {
        circleSessions.save(
            CircleSession(
                tokenHash = sessionTokens.hash(rawToken),
                circleId = circleId,
                createdAt = renewedAt,
                renewedAt = renewedAt,
                expiresAt = expiresAt,
            ),
        )
    }

    fun authenticateCircleSession(rawToken: String): AuthenticatedCircleSession? = AuthenticateCircleSessionCommand(
        circleSessions,
        sessionTokens,
        clock,
        CIRCLE_SESSION_TTL,
        SESSION_RENEW_AFTER,
    ).authenticate(rawToken)

    fun loginToCircle(
        slug: String,
        password: String,
        sourceIp: String? = "203.0.113.7",
        previousToken: String? = null,
    ): IssuedCircleSession = LoginToCircleCommand(
        circles,
        FakePasswordHasher,
        circleSessions,
        sessionTokens,
        circleLoginLimiter,
        LogoutFromCircleCommand(circleSessions, sessionTokens),
        clock,
        CIRCLE_SESSION_TTL,
    ).login(LoginToCircle.LoginToCircleRequest(slug, password, sourceIp, previousToken))

    fun logoutFromCircle(rawToken: String) = LogoutFromCircleCommand(circleSessions, sessionTokens).logout(rawToken)

    /** The stored session behind a raw token the fixture handed out; null when there is none. */
    fun storedSession(rawToken: String): CircleSession? =
        circleSessions.findByTokenHash(sessionTokens.hash(rawToken))

    fun setSharedLoginPassword(slug: String, password: String) =
        SetSharedLoginPasswordCommand(circles, CircleAccessPolicy(admins), FakePasswordHasher, circleSessions)
        .set(owner, slug, password)

    fun rename(slug: String, name: String): Circle =
        RenameCircleCommand(circles, CircleAccessPolicy(admins)).rename(owner, slug, name)

    fun view(slug: String): CircleView = viewAs(owner, slug)

    fun viewAs(actor: Actor?, slug: String): CircleView =
        ViewCircleCommand(circles, CircleAccessPolicy(admins)).view(actor, slug)

    fun list(): List<Circle> = ListCirclesCommand(circles).list(owner)

    fun listPlayers(slug: String, actor: Actor): List<Player> =
        ListPlayersCommand(circles, CircleAccessPolicy(admins), players).list(actor, slug)

    fun addPlayer(slug: String, actor: Actor, name: String?): Player = AddPlayerCommand(
        circles,
        CircleAccessPolicy(admins),
        players,
        memberships,
        playerIdGenerator,
        clock,
    ).add(actor, slug, name)

    fun create(
        name: String = "Lunch Crew",
        slug: String = "lunch-crew",
        password: String = "correct horse",
    ): Circle = CreateCircleCommand(circles, admins, FakePasswordHasher, idGenerator, clock)
        .create(owner, CreateCircle.CreateCircleRequest(name, slug, password))
}

/** The lifetime of a Circle session, as configured in `app.auth.circle-session-ttl`. */
internal val CIRCLE_SESSION_TTL: Duration = Duration.ofDays(180)

/** How long a Circle session is left alone before a request renews it, as in `app.auth.session-renew-after`. */
internal val SESSION_RENEW_AFTER: Duration = Duration.ofHours(24)

/** Hands out `circle-1`, `circle-2`, ... (or `<prefix>-1`, ...) so a test can refer to the ids it was given. */
internal class SequentialIdGenerator(private val prefix: String = "circle") : IdGenerator {
    private var counter = 0
    override fun newId(): String = "$prefix-${++counter}"
}

/** Keeps circles in insertion order; sorting is the use case's job, not the fake's. */
internal class InMemoryCircleRepository : CircleRepository {

    private val circles = LinkedHashMap<String, Circle>()

    val size: Int get() = circles.size

    override fun save(circle: Circle): Circle {
        circles[circle.id.value] = circle
        return circle
    }

    override fun findBySlug(slug: String): Circle? = circles.values.firstOrNull { it.slug == slug }

    override fun findAll(): List<Circle> = circles.values.toList()

    override fun existsBySlug(slug: String): Boolean = circles.values.any { it.slug == slug }
}

internal class InMemoryCircleAdminRepository : CircleAdminRepository {

    private val rows = mutableSetOf<Pair<String, String>>()

    override fun add(circleId: CircleId, accountId: AccountId) {
        rows += circleId.value to accountId.value
    }

    override fun isAdmin(circleId: CircleId, accountId: AccountId): Boolean =
        (circleId.value to accountId.value) in rows
}

/** Stands in for bcrypt: the hash is recognisable and never equal to the raw password. */
internal object FakePasswordHasher : PasswordHasher {
    override fun hash(rawPassword: String): String = "hashed:$rawPassword"

    override fun matches(rawPassword: String, passwordHash: String): Boolean =
        hash(rawPassword) == passwordHash
}

/** Hands out `token-1`, `token-2`, ... and hashes them so the stored digest never equals the token. */
internal class SequentialSessionTokens : SessionTokens {
    private var counter = 0
    override fun generate(): String = "token-${++counter}"
    override fun hash(token: String): String = "hash-of-$token"
}

/** Keeps sessions by token digest, as the JPA adapter does; the use cases never look inside. */
internal class InMemoryCircleSessionRepository : CircleSessionRepository {

    private val sessions = LinkedHashMap<String, CircleSession>()

    val size: Int get() = sessions.size

    override fun save(session: CircleSession): CircleSession {
        sessions[session.tokenHash] = session
        return session
    }

    override fun findByTokenHash(tokenHash: String): CircleSession? = sessions[tokenHash]

    override fun deleteByTokenHash(tokenHash: String) {
        sessions.remove(tokenHash)
    }

    override fun renew(tokenHash: String, renewedAt: Instant, expiresAt: Instant): Boolean {
        val session = sessions[tokenHash] ?: return false
        sessions[tokenHash] = session.copy(renewedAt = renewedAt, expiresAt = expiresAt)
        return true
    }

    override fun deleteByCircle(circleId: CircleId) {
        sessions.values.removeIf { it.circleId == circleId }
    }

    override fun deleteExpiredBefore(now: Instant) {
        sessions.values.removeIf { it.isExpired(now) }
    }
}

/** Keeps Circle Memberships as (circle, player) pairs, in insertion order. */
internal class InMemoryCircleMembershipRepository : CircleMembershipRepository {

    private val rows = mutableListOf<CircleMembership>()

    override fun save(membership: CircleMembership): CircleMembership {
        rows += membership
        return membership
    }

    /** The ids of the Players that have a Circle Membership in [circleId]. */
    fun playerIdsIn(circleId: CircleId): Set<String> =
        rows.filter { it.circleId == circleId }.map { it.playerId.value }.toSet()
}

/** Keeps Players by id; the name key is computed from the stored name, as the JPA adapter does. */
internal class InMemoryPlayerRepository(
    private val memberships: InMemoryCircleMembershipRepository,
) : PlayerRepository {

    private val players = LinkedHashMap<String, Player>()

    override fun save(player: Player): Player {
        players[player.id.value] = player
        return player
    }

    override fun existsByNameKey(nameKey: String): Boolean =
        players.values.any { playerNameKey(it.name) == nameKey }

    override fun findByCircle(circleId: CircleId): List<Player> {
        val ids = memberships.playerIdsIn(circleId)
        return players.values.filter { it.id.value in ids }
    }

    override fun findByIds(ids: Collection<PlayerId>): List<Player> =
        ids.mapNotNull { players[it.value] }
}

/** Keeps Plays by id, in insertion order, so a test can see exactly what a refused use case left behind. */
internal class InMemoryPlayRepository : PlayRepository {

    private val plays = LinkedHashMap<String, Play>()

    /** Every Play saved so far, in the order they were saved. */
    val saved: List<Play> get() = plays.values.toList()

    override fun save(play: Play): Play {
        plays[play.id.value] = play
        return play
    }

    override fun delete(id: PlayId) {
        plays.remove(id.value)
    }

    override fun find(id: PlayId): Play? = plays[id.value]

    override fun findLatest(circleId: CircleId, gameType: GameType): Play? =
        plays.values
            .filter { it.circleId == circleId && it.gameType == gameType.key && it.finishedAt != null }
            .sortedWith(NEWEST_ACTIVITY_FIRST)
            .firstOrNull()

    override fun findRecent(circleId: CircleId, limit: Int): List<Play> =
        plays.values
            .filter { it.circleId == circleId && it.finishedAt != null }
            .sortedWith(NEWEST_ACTIVITY_FIRST)
            .take(limit)

    override fun findRunning(circleId: CircleId): List<Play> =
        plays.values
            .filter { it.circleId == circleId && it.finishedAt == null }
            .sortedWith(NEWEST_ACTIVITY_FIRST)
}

/** The order every PlayRepository read uses: last activity descending, then play id descending. */
private val NEWEST_ACTIVITY_FIRST = compareByDescending<Play> { it.lastActivityAt }.thenByDescending { it.id.value }
