package mittag.tichu.infra.rest

import jakarta.servlet.http.Cookie
import mittag.main.Application
import mittag.testsupport.OWNER_EMAIL_PROPERTY
import mittag.testsupport.OWNER_HASH_PROPERTY
import mittag.testsupport.PostgresBackedIntegrationTest
import mittag.testsupport.circleSession
import mittag.testsupport.ownerSession
import com.jayway.jsonpath.JsonPath
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import kotlin.test.assertEquals

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and records Tichu Games over
 * the game endpoint with MockMvc. Circles are created as the configured Owner; Players are added through the
 * Players endpoint. Player names are unique across the whole database, which every test in the JVM shares, so
 * each test uses names and slugs of its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class TichuGameIntegrationTest(
    @Autowired private val context: WebApplicationContext,
    @Autowired private val jdbc: JdbcTemplate,
) : PostgresBackedIntegrationTest() {

    private val mockMvc: MockMvc = MockMvcBuilders.webAppContextSetup(context)
        .apply<DefaultMockMvcBuilder>(springSecurity())
        .build()

    private val owner: Cookie by lazy { mockMvc.ownerSession() }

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

    private fun addPlayer(slug: String, cookie: Cookie, name: String): String =
        mockMvc.perform(
            post("/api/circles/$slug/players")
                .cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"$name"}"""),
        ).andExpect(status().isCreated).andReturn().let { JsonPath.read<String>(it.response.contentAsString, "$.id") }

    private fun recordGame(slug: String, cookie: Cookie?, body: String): ResultActions {
        val request = post("/api/circles/$slug/tichu/games")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
        return mockMvc.perform(cookie?.let { request.cookie(it) } ?: request)
    }

    /** Two Players (Anna, Ben) and two Guests (Sam, Dora): Team 1 is Anna and Sam, Team 2 is Ben and Dora. */
    private fun twoPlayersTwoGuests(annaId: String, benId: String): String = """
        {"beschiss":false,"teams":[
          {"baseScore":60,"seats":[
            {"playerId":"$annaId","position":1,"call":"SMALL","bombs":0},
            {"guestName":"Sam","position":4,"call":"NONE","bombs":0}]},
          {"baseScore":40,"seats":[
            {"playerId":"$benId","position":2,"call":"NONE","bombs":0},
            {"guestName":"Dora","position":3,"call":"NONE","bombs":0}]}]}
    """.trimIndent()

    /** Rows of a Circle's Plays: the Play rows themselves, or the rows of a table keyed by play_id. */
    private fun countPlays(slug: String): Int = jdbc.queryForObject(
        "select count(*) from plays p join circles c on c.id = p.circle_id where c.slug = ?",
        Int::class.java,
        slug,
    )!!

    private fun countOfPlay(table: String, slug: String): Int = jdbc.queryForObject(
        """
        select count(*) from $table t
        where t.play_id in (select p.id from plays p join circles c on c.id = p.circle_id where c.slug = ?)
        """.trimIndent(),
        Int::class.java,
        slug,
    )!!

    /** The seats of a Circle's Tichu Games: they hang off the Game, so the count goes through tichu_games. */
    private fun countSeats(slug: String): Int = jdbc.queryForObject(
        """
        select count(*) from tichu_game_seats s
        join tichu_games g on g.id = s.game_id
        where g.play_id in (select p.id from plays p join circles c on c.id = p.circle_id where c.slug = ?)
        """.trimIndent(),
        Int::class.java,
        slug,
    )!!

    @Test
    fun `a shared login records a game of two players and two guests, answering 201 with both scores`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaId = addPlayer(slug, cookie, uniqueName("Anna"))
        val benId = addPlayer(slug, cookie, uniqueName("Ben"))

        recordGame(slug, cookie, twoPlayersTwoGuests(annaId, benId))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.playId").isNotEmpty)
            .andExpect(jsonPath("$.startedAt").isNotEmpty)
            .andExpect(jsonPath("$.beschiss").value(false))
            .andExpect(jsonPath("$.teams[0].baseScore").value(60))
            .andExpect(jsonPath("$.teams[0].score").value(160))
            .andExpect(jsonPath("$.teams[1].baseScore").value(40))
            .andExpect(jsonPath("$.teams[1].score").value(40))
            .andExpect(jsonPath("$.teams[0].seats[0].playerId").value(annaId))
            .andExpect(jsonPath("$.teams[0].seats[0].call").value("SMALL"))
            .andExpect(jsonPath("$.teams[0].seats[1].guestName").value("Sam"))
            .andExpect(jsonPath("$.teams[0].seats[1].playerId").isEmpty)

        // The Play, its participants and the Game are stored: one of each, four seats.
        assertEquals(1, countPlays(slug))
        assertEquals(4, countOfPlay("play_participants", slug))
        assertEquals(1, countOfPlay("tichu_games", slug))
        assertEquals(4, countSeats(slug))
    }

    @Test
    fun `without a session the game route answers 401 unauthenticated`() {
        val slug = createCircle(uniqueSlug())

        recordGame(slug, cookie = null, body = """{"beschiss":false,"teams":[]}""")
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login of another circle answers 403 forbidden and records nothing`() {
        val slug = createCircle(uniqueSlug())
        val otherSlug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaId = addPlayer(slug, cookie, uniqueName("Anna"))
        val benId = addPlayer(slug, cookie, uniqueName("Ben"))
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        recordGame(slug, otherCookie, twoPlayersTwoGuests(annaId, benId))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        assertEquals(0, countPlays(slug))
    }

    @Test
    fun `the owner records a game in any circle, answering 201`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaId = addPlayer(slug, cookie, uniqueName("Anna"))
        val benId = addPlayer(slug, cookie, uniqueName("Ben"))

        recordGame(slug, owner, twoPlayersTwoGuests(annaId, benId))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.teams[0].score").value(160))
    }

    @Test
    fun `the same player in two seats answers 400 invalid line-up on the seats field and stores nothing`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaId = addPlayer(slug, cookie, uniqueName("Anna"))
        val body = twoPlayersTwoGuests(annaId, annaId)

        recordGame(slug, cookie, body)
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("INVALID_LINE_UP"))
            .andExpect(jsonPath("$.field").value("seats"))
        assertEquals(0, countPlays(slug))
    }

    @Test
    fun `base scores that do not add up to 100 answer 400 game invalid on the base score field and store nothing`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaId = addPlayer(slug, cookie, uniqueName("Anna"))
        val benId = addPlayer(slug, cookie, uniqueName("Ben"))
        val body = twoPlayersTwoGuests(annaId, benId).replace("\"baseScore\":40", "\"baseScore\":50")

        recordGame(slug, cookie, body)
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.code").value("GAME_INVALID"))
            .andExpect(jsonPath("$.field").value("baseScore"))
        assertEquals(0, countPlays(slug))
    }
}
