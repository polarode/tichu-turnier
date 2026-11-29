package mittag.core.application.usecase

import mittag.core.domain.CircleAccess
import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.UnauthenticatedException
import mittag.core.vocabulary.SlugTakenException
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pure unit tests for the Circle use cases over in-memory fakes: no Spring context, no database.
 * Each test names one rule from the Circle spec and asserts it through the use case's public API.
 */
class CircleUseCasesTest {

    private val fixture = CircleFixture()

    // --- shared login password ------------------------------------------------------------

    @Test
    fun `stores the new password as a hash and keeps the name and slug`() {
        fixture.create(name = "Lunch Crew", slug = "lunch-crew", password = "old password")

        fixture.setSharedLoginPassword("lunch-crew", "new password")

        val stored = fixture.circles.findBySlug("lunch-crew")!!
        assertEquals("hashed:new password", stored.sharedLoginPasswordHash)
        assertEquals("Lunch Crew", stored.name)
        assertEquals("lunch-crew", stored.slug)
    }

    @Test
    fun `setting a new password revokes that circle's shared login sessions and keeps another circle's`() {
        val crew = fixture.create(slug = "lunch-crew", password = "old password")
        val other = fixture.create(name = "Other Crew", slug = "other-crew", password = "other password")
        fixture.saveCircleSession("crew-token", crew.id, FIXED_NOW, FIXED_NOW.plus(CIRCLE_SESSION_TTL))
        fixture.saveCircleSession("other-token", other.id, FIXED_NOW, FIXED_NOW.plus(CIRCLE_SESSION_TTL))

        fixture.setSharedLoginPassword("lunch-crew", "new password")

        assertNull(fixture.authenticateCircleSession("crew-token"))
        assertEquals(SharedLoginActor(other.id), fixture.authenticateCircleSession("other-token")?.actor)
    }

    @Test
    fun `refuses a password shorter than 8 characters and keeps the old hash`() {
        fixture.create(slug = "lunch-crew", password = "old password")

        val error = assertFailsWith<InvalidFieldException> {
            fixture.setSharedLoginPassword("lunch-crew", "short")
        }

        assertEquals("password", error.field)
        assertEquals("hashed:old password", fixture.circles.findBySlug("lunch-crew")!!.sharedLoginPasswordHash)
    }

    @Test
    fun `reports setting the password of an unknown slug as not found`() {
        assertFailsWith<NotFoundException> { fixture.setSharedLoginPassword("no-such-crew", "new password") }
    }

    // --- rename ---------------------------------------------------------------------------

    @Test
    fun `renames the circle to the trimmed name and keeps its slug and password`() {
        val created = fixture.create(slug = "lunch-crew", password = "correct horse")

        val renamed = fixture.rename("lunch-crew", "  Friday Crew ")

        assertEquals("Friday Crew", renamed.name)
        assertEquals("lunch-crew", renamed.slug)
        assertEquals("hashed:correct horse", renamed.sharedLoginPasswordHash)
        assertEquals(created.id, renamed.id)
        assertEquals(renamed, fixture.circles.findBySlug("lunch-crew"))
    }

    @Test
    fun `allows a name that another circle already has`() {
        fixture.create(name = "Friday Crew", slug = "friday-one")
        fixture.create(name = "Lunch Crew", slug = "lunch-crew")

        assertEquals("Friday Crew", fixture.rename("lunch-crew", "Friday Crew").name)
    }

    @Test
    fun `refuses a blank name and keeps the old one`() {
        fixture.create(name = "Lunch Crew", slug = "lunch-crew")

        val error = assertFailsWith<InvalidFieldException> { fixture.rename("lunch-crew", " ") }

        assertEquals("name", error.field)
        assertEquals("Lunch Crew", fixture.circles.findBySlug("lunch-crew")!!.name)
    }

    @Test
    fun `reports renaming an unknown slug as not found`() {
        assertFailsWith<NotFoundException> { fixture.rename("no-such-crew", "Friday Crew") }
    }

    // --- view -----------------------------------------------------------------------------

    @Test
    fun `shows the owner its own circle with owner access, even as its circle admin`() {
        val created = fixture.create()

        val view = fixture.view(created.slug)

        assertEquals(created, view.circle)
        assertEquals(CircleAccess.OWNER, view.access)
    }

    @Test
    fun `reports an unknown slug as not found`() {
        assertFailsWith<NotFoundException> { fixture.view("no-such-crew") }
    }

    @Test
    fun `a known slug without an actor is refused as unauthenticated`() {
        fixture.create(slug = "lunch-crew")

        assertFailsWith<UnauthenticatedException> { fixture.viewAs(null, "lunch-crew") }
    }

    @Test
    fun `an unknown slug without an actor is refused as not found, before authentication`() {
        assertFailsWith<NotFoundException> { fixture.viewAs(null, "no-such-crew") }
    }

    // --- list -----------------------------------------------------------------------------

    @Test
    fun `lists every circle sorted by name, ignoring case`() {
        fixture.create(name = "beta", slug = "beta-crew")
        fixture.create(name = "Gamma", slug = "gamma-crew")
        fixture.create(name = "alpha", slug = "alpha-crew")

        assertEquals(listOf("alpha", "beta", "Gamma"), fixture.list().map { it.name })
    }

    // --- create ---------------------------------------------------------------------------

    @Test
    fun `creates the circle with a trimmed name and the given slug`() {
        val circle = fixture.create(name = "  Lunch Crew  ", slug = "lunch-crew")

        assertEquals("Lunch Crew", circle.name)
        assertEquals("lunch-crew", circle.slug)
        assertEquals(FIXED_NOW, circle.createdAt)
        assertEquals(circle, fixture.circles.findBySlug("lunch-crew"))
    }

    @Test
    fun `stores the password only as its hash`() {
        val circle = fixture.create(password = "correct horse")

        assertNotEquals("correct horse", circle.sharedLoginPasswordHash)
        assertEquals("hashed:correct horse", circle.sharedLoginPasswordHash)
    }

    @Test
    fun `makes the creator a circle admin of the new circle`() {
        val circle = fixture.create()

        assertTrue(fixture.admins.isAdmin(circle.id, fixture.owner.id))
    }

    @Test
    fun `refuses a blank name after trimming and stores nothing`() {
        val error = assertFailsWith<InvalidFieldException> { fixture.create(name = "   \t ") }

        assertEquals("name", error.field)
        assertEquals(0, fixture.circles.size)
    }

    @Test
    fun `accepts a name of exactly 80 characters after trimming and refuses 81`() {
        val accepted = fixture.create(name = " ${"a".repeat(80)} ", slug = "boundary-ok")
        assertEquals(80, accepted.name.length)

        val error = assertFailsWith<InvalidFieldException> {
            fixture.create(name = "a".repeat(81), slug = "boundary-too-long")
        }
        assertEquals("name", error.field)
    }

    @Test
    fun `refuses a slug outside a-z, 0-9 and hyphen at 3 to 40 characters without normalizing it`() {
        listOf("Lunch-Crew", "lunch crew", " lunch-crew", "lunch_crew", "ab", "a".repeat(41)).forEach { slug ->
            val error = assertFailsWith<InvalidFieldException> { fixture.create(slug = slug) }
            assertEquals("slug", error.field, "slug '$slug' must be refused")
        }
        assertEquals(0, fixture.circles.size)
    }

    @Test
    fun `accepts a slug of exactly 3 and exactly 40 characters`() {
        fixture.create(slug = "abc")
        fixture.create(slug = "a".repeat(40), name = "Other")

        assertEquals(2, fixture.circles.size)
    }

    @Test
    fun `refuses a slug that another circle already uses`() {
        fixture.create(slug = "lunch-crew")

        val error = assertFailsWith<SlugTakenException> {
            fixture.create(name = "Other Crew", slug = "lunch-crew")
        }

        assertEquals("slug", error.field)
        assertEquals(1, fixture.circles.size)
    }

    @Test
    fun `refuses a password shorter than 8 or longer than 72 characters or bytes`() {
        // 40 umlauts are 40 characters but 80 bytes, past what bcrypt reads.
        listOf("1234567", "a".repeat(73), "ä".repeat(40)).forEach { password ->
            val error = assertFailsWith<InvalidFieldException> { fixture.create(password = password) }
            assertEquals("password", error.field)
        }
        assertEquals(0, fixture.circles.size)
    }

    @Test
    fun `accepts a password of exactly 8 and exactly 72 characters`() {
        fixture.create(slug = "short-pw", password = "a".repeat(8))
        fixture.create(slug = "long-pw", password = "b".repeat(72))

        assertEquals(2, fixture.circles.size)
    }
}
