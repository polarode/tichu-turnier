package mittag.core.infra.rest

import com.jayway.jsonpath.JsonPath
import jakarta.servlet.http.Cookie
import kotlin.test.assertEquals
import mittag.main.Application
import mittag.testsupport.OWNER_EMAIL_PROPERTY
import mittag.testsupport.OWNER_HASH_PROPERTY
import mittag.testsupport.PostgresBackedIntegrationTest
import mittag.testsupport.circleSession
import mittag.testsupport.ownerSession
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

/** A password the Circle use cases accept (8 to 72 characters). */
private const val PASSWORD = "correct horse"

/**
 * Integration test: boots the real mittag context against Testcontainers PostgreSQL and reads the Circle's recent Plays
 * over MockMvc. Six Tichu Games are recorded through the game endpoint, as a table would, and the list is checked against
 * the scores those recordings answered. Player names are unique across the whole database, so each test uses its own.
 */
@SpringBootTest(
    classes = [Application::class],
    properties = [OWNER_EMAIL_PROPERTY, OWNER_HASH_PROPERTY],
)
class RecentPlaysIntegrationTest(
    @Autowired private val context: WebApplicationContext,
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

    private fun recordGame(slug: String, cookie: Cookie, body: String): ResultActions = mockMvc.perform(
        post("/api/circles/$slug/tichu/games")
            .cookie(cookie)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body),
    )

    private fun recentPlays(slug: String, cookie: Cookie?): ResultActions {
        val request = get("/api/circles/$slug/plays/recent")
        return mockMvc.perform(cookie?.let { request.cookie(it) } ?: request)
    }

    /** One seat: a Player by id, or a Guest by name; a null [position] leaves the seat out of the finish. */
    private fun seat(
        position: Int?,
        call: String = "NONE",
        playerId: String? = null,
        guestName: String? = null,
        bombs: Int = 0,
    ): String {
        val who = if (playerId != null) """"playerId":"$playerId"""" else """"guestName":"$guestName""""
        return """{$who,"position":${position ?: "null"},"call":"$call","bombs":$bombs}"""
    }

    private fun game(beschiss: Boolean, base0: Int, base1: Int, team0: List<String>, team1: List<String>): String =
        """{"beschiss":$beschiss,"teams":[
          {"baseScore":$base0,"seats":[${team0.joinToString(",")}]},
          {"baseScore":$base1,"seats":[${team1.joinToString(",")}]}]}""".trimIndent()

    /** What a recording answered: the Play, its beschiss flag and the two team scores. */
    private data class Recorded(val playId: String, val beschiss: Boolean, val score0: Int, val score1: Int)

    @Disabled
    @Test
    fun `a shared login reads the last five tichu plays, newest first, with seats and game scores`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val annaName = uniqueName("Anna")
        val benName = uniqueName("Ben")
        val anna = addPlayer(slug, cookie, annaName)
        val ben = addPlayer(slug, cookie, benName)

        // Games 1 to 6 in recording order. Game 1 is the one the list leaves out.
        val games = listOf(
            // 1: plain game, base 60/40, scores 60 and 40.
            game(false, 60, 40,
                listOf(seat(1, playerId = anna), seat(4, guestName = "Sam")),
                listOf(seat(2, playerId = ben), seat(3, guestName = "Dora"))),
            // 2: double win, base 0/0, scores 200 and 0.
            game(false, 0, 0,
                listOf(seat(1, playerId = anna), seat(2, guestName = "Sam")),
                listOf(seat(null, playerId = ben), seat(null, guestName = "Dora"))),
            // 3: successful small Tichu on base 60/40, scores 160 and 40.
            game(false, 60, 40,
                listOf(seat(1, "SMALL", playerId = anna), seat(4, guestName = "Sam", bombs = 2)),
                listOf(seat(2, playerId = ben), seat(3, guestName = "Dora"))),
            // 4: plain game, base 50/50, scores 50 and 50.
            game(false, 50, 50,
                listOf(seat(1, playerId = anna), seat(3, guestName = "Sam")),
                listOf(seat(2, playerId = ben), seat(4, guestName = "Dora"))),
            // 5: double win with beschiss set, base 0/0, scores 200 and 0.
            game(true, 0, 0,
                listOf(seat(2, playerId = anna), seat(1, guestName = "Sam")),
                listOf(seat(null, playerId = ben), seat(null, guestName = "Dora"))),
            // 6: failed grand Tichu by Ben, base 60/40, scores 60 and -160.
            game(false, 60, 40,
                listOf(seat(1, playerId = anna), seat(3, guestName = "Sam")),
                listOf(seat(2, "GRAND", playerId = ben), seat(4, guestName = "Dora"))),
        )
        val recorded = games.map { body ->
            val response = recordGame(slug, cookie, body).andExpect(status().isCreated).andReturn().response.contentAsString
            Recorded(
                playId = JsonPath.read(response, "$.playId"),
                beschiss = JsonPath.read(response, "$.beschiss"),
                score0 = JsonPath.read(response, "$.teams[0].score"),
                score1 = JsonPath.read(response, "$.teams[1].score"),
            )
        }

        val body = recentPlays(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(5))
            .andExpect(jsonPath("$[0].gameType").value("TICHU"))
            .andExpect(jsonPath("$[0].participants[0].seat").value(0))
            .andExpect(jsonPath("$[0].participants[0].playerId").value(anna))
            .andExpect(jsonPath("$[0].participants[0].name").value(annaName))
            .andExpect(jsonPath("$[0].participants[0].guestName").isEmpty)
            .andExpect(jsonPath("$[0].participants[1].seat").value(1))
            .andExpect(jsonPath("$[0].participants[1].name").isEmpty)
            .andExpect(jsonPath("$[0].participants[1].guestName").value("Sam"))
            .andExpect(jsonPath("$[0].participants[2].name").value(benName))
            .andExpect(jsonPath("$[0].participants[3].guestName").value("Dora"))
            .andExpect(jsonPath("$[0].details.beschiss").value(false))
            .andExpect(jsonPath("$[0].details.teams[0].baseScore").value(60))
            .andExpect(jsonPath("$[0].details.teams[1].score").value(-160))
            .andExpect(jsonPath("$[0].details.doubleWin").value(false))
            .andExpect(jsonPath("$[0].details.seats.length()").value(4))
            .andExpect(jsonPath("$[0].details.seats[0].seat").value(0))
            .andExpect(jsonPath("$[0].details.seats[0].position").value(1))
            .andExpect(jsonPath("$[0].details.seats[0].call").value("NONE"))
            .andExpect(jsonPath("$[0].details.seats[0].bombs").value(0))
            .andExpect(jsonPath("$[0].details.seats[2].position").value(2))
            .andExpect(jsonPath("$[0].details.seats[2].call").value("GRAND"))
            .andExpect(jsonPath("$[1].details.beschiss").value(true))
            .andExpect(jsonPath("$[1].details.doubleWin").value(true))
            .andExpect(jsonPath("$[1].details.seats[0].position").value(2))
            .andExpect(jsonPath("$[1].details.seats[1].position").value(1))
            .andExpect(jsonPath("$[1].details.seats[2].position").isEmpty)
            .andExpect(jsonPath("$[1].details.seats[3].position").isEmpty)
            .andExpect(jsonPath("$[3].details.doubleWin").value(false))
            .andExpect(jsonPath("$[3].details.seats[0].call").value("SMALL"))
            .andExpect(jsonPath("$[3].details.seats[1].seat").value(1))
            .andExpect(jsonPath("$[3].details.seats[1].position").value(4))
            .andExpect(jsonPath("$[3].details.seats[1].bombs").value(2))
            .andExpect(jsonPath("$[1].details.teams[0].score").value(200))
            .andExpect(jsonPath("$[3].details.teams[0].score").value(160))
            .andExpect(jsonPath("$[3].details.teams[1].score").value(40))
            .andExpect(jsonPath("$[4].details.teams[0].score").value(200))
            .andExpect(jsonPath("$[4].details.teams[1].score").value(0))
            .andReturn()
            .response.contentAsString

        // Newest first: games 6, 5, 4, 3, 2 by Play id; game 1 is absent. Each details block matches its recording.
        for (index in 0..4) {
            val expected = recorded[5 - index]
            assertEquals(expected.playId, JsonPath.read<String>(body, "$[$index].playId"))
            assertEquals(expected.beschiss, JsonPath.read<Boolean>(body, "$[$index].details.beschiss"))
            assertEquals(expected.score0, JsonPath.read<Int>(body, "$[$index].details.teams[0].score"))
            assertEquals(expected.score1, JsonPath.read<Int>(body, "$[$index].details.teams[1].score"))
        }
    }

    @Test
    fun `each recent play carries its last activity, which a standalone game sets to its start`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)
        val anna = addPlayer(slug, cookie, uniqueName("Anna"))
        recordGame(
            slug, cookie,
            game(false, 60, 40,
                listOf(seat(1, playerId = anna), seat(4, guestName = "Sam")),
                listOf(seat(2, guestName = "Ben"), seat(3, guestName = "Dora"))),
        ).andExpect(status().isCreated)

        val body = recentPlays(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].lastActivityAt").exists())
            .andReturn()
            .response.contentAsString

        assertEquals(JsonPath.read<String>(body, "$[0].startedAt"), JsonPath.read<String>(body, "$[0].lastActivityAt"))
    }

    @Test
    fun `a circle without plays answers 200 with an empty list`() {
        val slug = createCircle(uniqueSlug())
        val cookie = mockMvc.circleSession(slug, PASSWORD)

        recentPlays(slug, cookie)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `without a session the recent plays route answers 401 unauthenticated`() {
        val slug = createCircle(uniqueSlug())

        recentPlays(slug, cookie = null)
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
    }

    @Test
    fun `a shared login of another circle answers 403 forbidden`() {
        val slug = createCircle(uniqueSlug())
        val otherSlug = createCircle(uniqueSlug())
        val otherCookie = mockMvc.circleSession(otherSlug, PASSWORD)

        recentPlays(slug, otherCookie)
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
    }

    @Test
    fun `the owner reads the recent plays of any circle`() {
        val slug = createCircle(uniqueSlug())

        recentPlays(slug, owner)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(0))
    }
}
