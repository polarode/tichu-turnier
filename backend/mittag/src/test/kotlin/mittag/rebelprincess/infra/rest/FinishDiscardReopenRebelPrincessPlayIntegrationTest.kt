package mittag.rebelprincess.infra.rest

import com.jayway.jsonpath.JsonPath
import jakarta.servlet.http.Cookie
import mittag.main.Application
import mittag.testsupport.OWNER_EMAIL_PROPERTY
import mittag.testsupport.OWNER_HASH_PROPERTY
import mittag.testsupport.PostgresBackedIntegrationTest
import mittag.testsupport.circleSession
import mittag.testsupport.ownerSession
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and ends Rebel Princess Plays over
 * MockMvc: finish, discard and reopen, and the Play lists they change. Circles are created as the configured Owner. Player names are unique across the whole database,
 * so each test uses names and slugs of its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class FinishDiscardReopenRebelPrincessPlayIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val jdbc: JdbcTemplate,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

    /** A Player of the test, with the id and name the responses carry. */
    private data class Seated(val id: String, val name: String)

    private fun uniqueSlug(): String = "c-${UUID.randomUUID().toString().take(12)}"

    private fun uniqueName(prefix: String): String = "$prefix ${UUID.randomUUID().toString().take(8)}"

    private fun createCircle(slug: String): String {
        mockMvc.perform(
            post("/api/circles")
                .cookie(owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Lunch Crew","slug":"$slug","password":"$PASSWORD"}"""),
        ).andExpect(status().isCreated)
        return slug
    }

    private fun addPlayer(slug: String, cookie: Cookie, prefix: String): Seated {
        val name = uniqueName(prefix)
        val id = mockMvc.perform(
            post("/api/circles/$slug/players")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"$name"}"""),
        ).andExpect(status().isCreated).andReturn().let { JsonPath.read<String>(it.response.contentAsString, "$.id") }
        return Seated(id, name)
    }

    /** Sends [request] with [session] as its cookie, when there is one, and the JSON [body] if given. */
    private fun send(request: MockHttpServletRequestBuilder, session: Cookie?, body: String? = null): ResultActions {
        request.apply { session?.let { cookie(it) } }
        body?.let { request.contentType(MediaType.APPLICATION_JSON).content(it) }
        return mockMvc.perform(request)
    }

    private fun playPath(slug: String): String = "/api/circles/$slug/rebel-princess/plays"

    /** The body of `POST .../rebel-princess/plays` for the Players of [seats] in order, then one Guest named [guest]. */
    private fun startBody(seats: List<Seated>, guest: String? = null): String {
        val playerSeats = seats.map { """{"playerId":"${it.id}"}""" }
        val guestSeats = guest?.let { listOf("""{"guestName":"$it"}""") }.orEmpty()
        return """{"seats":[${(playerSeats + guestSeats).joinToString(",")}]}"""
    }

    /** Starts a Play and returns its id, after checking it is answered 201. */
    private fun startPlayId(slug: String, session: Cookie?, body: String): String =
        send(post(playPath(slug)), session, body)
            .andExpect(status().isCreated)
            .andReturn()
            .let { JsonPath.read<String>(it.response.contentAsString, "$.playId") }

    /** How many rows of [table] belong to the Play [playId], read straight from the database. */
    private fun rowsOf(table: String, playId: String): Int {
        val column = if (table == "plays") "id" else "play_id"
        return jdbc.queryForObject("select count(*) from $table where $column = ?", Int::class.java, playId)!!
    }

    private fun listPlays(slug: String, session: Cookie?, list: String): ResultActions =
        send(get("/api/circles/$slug/plays/$list"), session)

    /** The Play ids of a list response: `GET .../plays/recent` or `running`. */
    private fun playIdsOf(list: ResultActions): List<String> {
        val body = list.andExpect(status().isOk).andReturn().response.contentAsString
        return JsonPath.read(body, "$[*].playId")
    }

    private fun getPlay(slug: String, session: Cookie?, playId: String): ResultActions =
        send(get("${playPath(slug)}/$playId"), session)

    /** The body of `POST .../rounds`: the Round Card's name and the seats as given, each a JSON object of its own. */
    private fun roundBody(card: String, seats: List<String>): String =
        """{"card":"$card","seats":[${seats.joinToString(",")}]}"""

    private fun playerSeat(player: Seated, proposals: Int, princess: String? = null): String =
        """{"playerId":"${player.id}","proposals":$proposals${princess?.let { ""","princess":"$it"""" }.orEmpty()}}"""

    private fun endAction(slug: String, session: Cookie?, playId: String, action: String): ResultActions =
        send(post("${playPath(slug)}/$playId/$action"), session)

    private fun recordRound(slug: String, session: Cookie?, playId: String, body: String): ResultActions =
        send(post("${playPath(slug)}/$playId/rounds"), session, body)

    @Test
    fun `a play with three rounds where one joins and one drops out finishes with the right winner, and lists as recent`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Anna")
        val ben = addPlayer(slug, cookie, "Ben")
        val cara = addPlayer(slug, cookie, "Cara")
        val dan = addPlayer(slug, cookie, "Dan")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))
        recordRound(slug, cookie, playId, roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 2))))
            .andExpect(status().isCreated)
        // Dan joins in round two at seat 3; Cara sits in rounds one and two only.
        recordRound(
            slug, cookie, playId,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 3), playerSeat(ben, 4), playerSeat(cara, 5), playerSeat(dan, 3))),
        ).andExpect(status().isCreated)
        // Round three drops Cara out.
        recordRound(
            slug, cookie, playId,
            roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 4), playerSeat(ben, 4), playerSeat(dan, 6))),
        ).andExpect(status().isCreated)

        assertTrue(playId in playIdsOf(listPlays(slug, cookie, "running")))
        assertFalse(playId in playIdsOf(listPlays(slug, cookie, "recent")))

        endAction(slug, cookie, playId, "finish")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("FINISHED"))
            .andExpect(jsonPath("$.finishedAt").isNotEmpty)
            .andExpect(jsonPath("$.winners.length()").value(1))
            .andExpect(jsonPath("$.winners[0].seat").value(0))
            .andExpect(jsonPath("$.winners[0].playerId").value(anna.id))

        getPlay(slug, cookie, playId)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("FINISHED"))
            .andExpect(jsonPath("$.winners[0].name").value(anna.name))
            .andExpect(jsonPath("$.totals[0].average").value(3.0))
            .andExpect(jsonPath("$.totals[3].roundsPlayed").value(2))

        assertFalse(playId in playIdsOf(listPlays(slug, cookie, "running")))
        listPlays(slug, cookie, "recent")
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.status").value("FINISHED"))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.roundCount").value(3))
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.winnerSeats[0]").value(0))
        assertTrue(playId in playIdsOf(listPlays(slug, cookie, "recent")))

        recordRound(slug, cookie, playId, roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 4), playerSeat(ben, 5), playerSeat(dan, 5))))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("PLAY_STATE"))
    }

    @Test
    fun `discarding a play with no round answers 204 and the play is gone`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Eva")
        val ben = addPlayer(slug, cookie, "Finn")
        val cara = addPlayer(slug, cookie, "Gina")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))

        assertEquals(1, rowsOf("rebel_princess_plays", playId))
        assertEquals(3, rowsOf("play_participants", playId))

        endAction(slug, cookie, playId, "discard").andExpect(status().isNoContent)

        getPlay(slug, cookie, playId).andExpect(status().isNotFound)
        assertFalse(playId in playIdsOf(listPlays(slug, cookie, "running")))
        // Nothing of the Play is left in any table: its Rebel Princess rows went with it, and so did the Play.
        assertEquals(0, rowsOf("rebel_princess_round_seats", playId))
        assertEquals(0, rowsOf("rebel_princess_rounds", playId))
        assertEquals(0, rowsOf("rebel_princess_plays", playId))
        assertEquals(0, rowsOf("play_participants", playId))
        assertEquals(0, rowsOf("plays", playId))
    }

    @Test
    fun `discarding a play with rounds abandons it, and it lists as recent with no winner`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Hana")
        val ben = addPlayer(slug, cookie, "Ivo")
        val cara = addPlayer(slug, cookie, "Jule")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))
        recordRound(slug, cookie, playId, roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 2))))
            .andExpect(status().isCreated)

        endAction(slug, cookie, playId, "discard")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("ABANDONED"))
            .andExpect(jsonPath("$.winners.length()").value(0))
            .andExpect(jsonPath("$.finishedAt").isNotEmpty)
        assertTrue(playId in playIdsOf(listPlays(slug, cookie, "recent")))
        listPlays(slug, cookie, "recent")
            .andExpect(jsonPath("$[?(@.playId == '$playId')].details.status").value("ABANDONED"))
    }

    @Test
    fun `reopen by a shared login is forbidden, and the owner reopens a finished play to running with its rounds kept`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, "Kira")
        val ben = addPlayer(slug, cookie, "Lenz")
        val cara = addPlayer(slug, cookie, "Mona")
        val playId = startPlayId(slug, cookie, startBody(listOf(anna, ben, cara)))
        recordRound(slug, cookie, playId, roundBody("MASQUERADE_BALL", listOf(playerSeat(anna, 2), playerSeat(ben, 10), playerSeat(cara, 2))))
            .andExpect(status().isCreated)
        endAction(slug, cookie, playId, "finish").andExpect(status().isOk)

        endAction(slug, cookie, playId, "reopen")
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))

        endAction(slug, owner, playId, "reopen")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("RUNNING"))
            .andExpect(jsonPath("$.finishedAt").isEmpty)
            .andExpect(jsonPath("$.rounds.length()").value(1))
        assertTrue(playId in playIdsOf(listPlays(slug, cookie, "running")))
    }
}
