package mittag.core.application.usecase

import mittag.core.domain.SharedLoginActor
import mittag.core.vocabulary.ForbiddenException
import mittag.core.vocabulary.InvalidFieldException
import mittag.core.vocabulary.NotFoundException
import mittag.core.vocabulary.PlayerNameTakenException
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Pure unit tests for the Player use cases over in-memory fakes: no Spring context, no database.
 * Each test names one rule of the Player spec (glossary: Player, Circle Membership; issue #211).
 */
class PlayerUseCasesTest {

    private val fixture = CircleFixture()

    @Test
    fun `adds a player under its trimmed name with inner spaces collapsed and case kept, and lists it`() {
        fixture.create(slug = "lunch-crew")

        val added = fixture.addPlayer("lunch-crew", fixture.owner, "  Tom   Kraus ")

        assertEquals("Tom Kraus", added.name)
        assertEquals(listOf("Tom Kraus"), fixture.listPlayers("lunch-crew", fixture.owner).map { it.name })
    }

    @Test
    fun `collapses non-breaking and other Unicode spaces like plain ones when normalising a name`() {
        fixture.create(slug = "lunch-crew")

        val added = fixture.addPlayer("lunch-crew", fixture.owner, " Tom  Kraus ")

        assertEquals("Tom Kraus", added.name)
    }

    @Test
    fun `refuses a name that differs only by a non-breaking space from an existing one`() {
        fixture.create(slug = "lunch-crew")
        fixture.addPlayer("lunch-crew", fixture.owner, "Tom Kraus")

        assertFailsWith<PlayerNameTakenException> {
            fixture.addPlayer("lunch-crew", fixture.owner, "Tom Kraus")
        }
    }

    @Test
    fun `lists only the players of that circle, sorted by name ignoring case`() {
        fixture.create(slug = "lunch-crew")
        fixture.create(name = "Other Crew", slug = "other-crew")
        fixture.addPlayer("lunch-crew", fixture.owner, "bob")
        fixture.addPlayer("lunch-crew", fixture.owner, "Carl")
        fixture.addPlayer("lunch-crew", fixture.owner, "anna")
        fixture.addPlayer("other-crew", fixture.owner, "Dora")

        val names = fixture.listPlayers("lunch-crew", fixture.owner).map { it.name }

        assertEquals(listOf("anna", "bob", "Carl"), names)
    }

    @Test
    fun `refuses a blank or missing name as invalid on the name field and stores nothing`() {
        fixture.create(slug = "lunch-crew")

        val blank = assertFailsWith<InvalidFieldException> { fixture.addPlayer("lunch-crew", fixture.owner, "   ") }
        val missing = assertFailsWith<InvalidFieldException> { fixture.addPlayer("lunch-crew", fixture.owner, null) }

        assertEquals("name", blank.field)
        assertEquals("name", missing.field)
        assertEquals(emptyList(), fixture.listPlayers("lunch-crew", fixture.owner))
    }

    @Test
    fun `accepts a name of exactly 40 characters after normalising and refuses 41`() {
        fixture.create(slug = "lunch-crew")
        val forty = "a".repeat(40)

        assertEquals(forty, fixture.addPlayer("lunch-crew", fixture.owner, "  $forty  ").name)
        val error = assertFailsWith<InvalidFieldException> {
            fixture.addPlayer("lunch-crew", fixture.owner, "b".repeat(41))
        }
        assertEquals("name", error.field)
    }

    @Test
    fun `refuses a name taken in another circle, ignoring case and spacing, and stores nothing`() {
        fixture.create(slug = "lunch-crew")
        fixture.create(name = "Other Crew", slug = "other-crew")
        fixture.addPlayer("other-crew", fixture.owner, "Tom Kraus")

        val error = assertFailsWith<PlayerNameTakenException> {
            fixture.addPlayer("lunch-crew", fixture.owner, "tom  kraus")
        }

        assertEquals("name", error.field)
        assertEquals(emptyList(), fixture.listPlayers("lunch-crew", fixture.owner))
    }

    @Test
    fun `refuses a name already taken in the same circle, ignoring case`() {
        fixture.create(slug = "lunch-crew")
        fixture.addPlayer("lunch-crew", fixture.owner, "Tom Kraus")

        assertFailsWith<PlayerNameTakenException> {
            fixture.addPlayer("lunch-crew", fixture.owner, "TOM KRAUS")
        }
    }

    @Test
    fun `a shared login of the circle may list and add its players`() {
        fixture.create(slug = "lunch-crew")
        val circleId = fixture.circles.findBySlug("lunch-crew")!!.id
        val actor = SharedLoginActor(circleId)

        fixture.addPlayer("lunch-crew", actor, "Tom Kraus")

        assertEquals(listOf("Tom Kraus"), fixture.listPlayers("lunch-crew", actor).map { it.name })
    }

    @Test
    fun `the owner may list and add the players of any circle`() {
        fixture.create(slug = "lunch-crew")

        fixture.addPlayer("lunch-crew", fixture.owner, "Tom Kraus")

        assertEquals(listOf("Tom Kraus"), fixture.listPlayers("lunch-crew", fixture.owner).map { it.name })
    }

    @Test
    fun `a shared login of another circle is refused as forbidden`() {
        fixture.create(slug = "lunch-crew")
        val other = fixture.create(name = "Other Crew", slug = "other-crew")
        val actor = SharedLoginActor(other.id)

        assertFailsWith<ForbiddenException> { fixture.listPlayers("lunch-crew", actor) }
        assertFailsWith<ForbiddenException> { fixture.addPlayer("lunch-crew", actor, "Tom Kraus") }
        assertEquals(emptyList(), fixture.listPlayers("lunch-crew", fixture.owner))
    }

    @Test
    fun `an unknown slug is refused as not found before the actor's access is checked`() {
        assertFailsWith<NotFoundException> { fixture.listPlayers("no-such-crew", fixture.owner) }
        assertFailsWith<NotFoundException> { fixture.addPlayer("no-such-crew", fixture.owner, "Tom Kraus") }
    }
}
