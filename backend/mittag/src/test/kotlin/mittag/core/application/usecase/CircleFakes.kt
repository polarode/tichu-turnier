package mittag.core.application.usecase

import mittag.core.application.api.CircleView
import mittag.core.application.api.CreateCircle
import mittag.core.domain.Account
import mittag.core.domain.AccountId
import mittag.core.domain.AccountRole
import mittag.core.domain.Circle
import mittag.core.domain.CircleAdminRepository
import mittag.core.domain.CircleId
import mittag.core.domain.CircleRepository
import mittag.core.domain.IdGenerator
import mittag.core.domain.PasswordHasher
import java.time.Clock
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
    private val clock: Clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC)

    fun setSharedLoginPassword(slug: String, password: String) =
        SetSharedLoginPasswordCommand(circles, CircleAccessPolicy(admins), FakePasswordHasher).set(owner, slug, password)

    fun rename(slug: String, name: String): Circle =
        RenameCircleCommand(circles, CircleAccessPolicy(admins)).rename(owner, slug, name)

    fun view(slug: String): CircleView = ViewCircleCommand(circles, CircleAccessPolicy(admins)).view(owner, slug)

    fun list(): List<Circle> = ListCirclesCommand(circles).list(owner)

    fun create(
        name: String = "Lunch Crew",
        slug: String = "lunch-crew",
        password: String = "correct horse",
    ): Circle = CreateCircleCommand(circles, admins, FakePasswordHasher, idGenerator, clock)
        .create(owner, CreateCircle.CreateCircleRequest(name, slug, password))
}

/** Hands out `circle-1`, `circle-2`, ... so a test can refer to the ids it was given. */
internal class SequentialIdGenerator : IdGenerator {
    private var counter = 0
    override fun newId(): String = "circle-${++counter}"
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
